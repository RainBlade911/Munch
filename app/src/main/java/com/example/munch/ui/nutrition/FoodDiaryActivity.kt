package com.example.munch.ui.nutrition

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.doAfterTextChanged
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.munch.MunchApplication
import com.example.munch.R
import com.example.munch.data.local.entity.FoodLogEntity
import com.example.munch.data.local.entity.FoodProductEntity
import com.example.munch.data.repository.Nutrients
import com.example.munch.data.repository.NutritionRateLimitException
import com.example.munch.domain.model.CalorieEstimate
import com.example.munch.domain.model.Goal
import com.example.munch.ui.main.MainActivity
import com.example.munch.ui.scanner.BarcodeScannerActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Calendar
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

class FoodDiaryActivity : AppCompatActivity() {
    private val container get() = (application as MunchApplication).container
    private val diary get() = container.foodDiaryRepository
    private var userId = 0L
    private lateinit var summary: TextView
    private var estimatedGoals: Nutrients? = null
    private var totals = Nutrients(0.0, 0.0, 0.0, 0.0)
    private lateinit var dailyProgress: LinearLayout
    private lateinit var logList: LinearLayout
    private lateinit var status: TextView
    private lateinit var scannedFood: TextView
    private var busy = false
    private var pendingBarcode: String? = null
    private val barcodeScanner = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.getStringExtra(EXTRA_BARCODE)?.let { barcode ->
                if (::status.isInitialized) lookupBarcode(barcode) else pendingBarcode = barcode
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            val account = container.getSignedInAccountUseCase()
            if (account == null) {
                finish()
                return@launch
            }
            userId = account.userId
            estimatedGoals = CalorieEstimate.forAccount(account)?.toDouble()?.let { calories ->
                val proteinShare = if (account.goal == Goal.STAY_HEALTHY) 0.20 else 0.25
                Nutrients(
                    calories,
                    (calories * proteinShare / 4).roundToInt().toDouble(),
                    (calories * (0.70 - proteinShare) / 4).roundToInt().toDouble(),
                    (calories * 0.30 / 9).roundToInt().toDouble()
                )
            }
            showDiary()
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                dayBounds().collectLatest { (start, end) ->
                    diary.observeLogs(userId, start, end).collect(::showLogs)
                }
            }
        }
    }

    private fun showDiary() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.color.munch_background)
        }
        val content = column()
        val scroll = ScrollView(this).apply { addView(content) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val footer = column()
        footer.button(R.string.nutrition_back) { finish() }
        root.addView(footer, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)

        val nutrition = content.section(R.string.nutrition_today)
        summary = nutrition.label("")
        dailyProgress = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        nutrition.addView(dailyProgress)
        showProgress()
        nutrition.button(R.string.nutrition_edit_goals, ::editGoals)

        val scans = content.section(R.string.nutrition_scanned_food)
        scannedFood = scans.label(getString(R.string.nutrition_no_scan))
        scans.button(R.string.scan_barcode_button) {
            if (!busy) {
                barcodeScanner.launch(Intent(this, BarcodeScannerActivity::class.java)
                    .putExtra(MainActivity.EXTRA_USER_ID, userId)
                    .putExtra(BarcodeScannerActivity.EXTRA_RETURN_BARCODE, true))
            }
        }
        scans.button(R.string.nutrition_barcode) { promptLookup(true) }

        val log = content.section(R.string.nutrition_logged_foods)
        log.button(R.string.nutrition_search) { promptLookup(false) }
        log.button(R.string.nutrition_manual) { editFood(null) }
        status = log.label("").apply {
            visibility = android.view.View.GONE
            accessibilityLiveRegion = android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        logList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        log.addView(logList)
        pendingBarcode?.let(::lookupBarcode)
        pendingBarcode = null
        if (!intent.getBooleanExtra(EXTRA_HANDLED, false)) {
            intent.getStringExtra(EXTRA_BARCODE)?.let(::lookupBarcode)
            intent.putExtra(EXTRA_HANDLED, true)
        }
    }

    private fun LinearLayout.section(title: Int): LinearLayout {
        val body = column()
        body.label(getString(title), 20f).apply {
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            ViewCompat.setAccessibilityHeading(this, true)
        }
        val card = MaterialCardView(this@FoodDiaryActivity).apply { addView(body) }
        addView(card, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = (12 * resources.displayMetrics.density).toInt()
        })
        return body
    }

    private fun dayBounds() = flow {
        while (true) {
            val day = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val start = day.timeInMillis
            day.add(Calendar.DAY_OF_MONTH, 1)
            emit(start to day.timeInMillis)
            delay((day.timeInMillis - System.currentTimeMillis()).coerceIn(1, 30_000))
        }
    }.distinctUntilChanged()

    private fun showLogs(logs: List<FoodLogEntity>) {
        totals = Nutrients(
            logs.sumOf { it.calories },
            logs.sumOf { it.proteinGrams },
            logs.sumOf { it.carbohydrateGrams },
            logs.sumOf { it.fatGrams }
        )
        summary.text = getString(R.string.nutrition_total_grams, logs.sumOf { it.quantityGrams })
        showProgress()
        logList.removeAllViews()
        if (logs.isEmpty()) logList.label(getString(R.string.nutrition_empty))
        for (entry in logs) {
            logList.label(entry.foodName, 18f)
            val meals = resources.getStringArray(R.array.nutrition_meals)
            val meal = MEALS.indexOf(entry.mealType).let { meals.getOrNull(it) ?: entry.mealType }
            logList.label(getString(R.string.nutrition_entry, entry.quantityGrams, meal))
            logList.label(format(Nutrients(
                entry.calories, entry.proteinGrams, entry.carbohydrateGrams, entry.fatGrams
            )))
            logList.button(R.string.nutrition_remove) {
                MaterialAlertDialogBuilder(this)
                    .setTitle(getString(R.string.nutrition_remove_title, entry.foodName))
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.nutrition_remove) { _, _ ->
                        lifecycleScope.launch {
                            try {
                                diary.delete(userId, entry.id)
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                notify(R.string.nutrition_save_error)
                            }
                        }
                    }.show()
            }
        }
    }

    private fun showProgress() {
        val customGoals = diary.getGoals(userId)
        val goals = customGoals ?: estimatedGoals
        dailyProgress.removeAllViews()
        dailyProgress.label(getString(when {
            customGoals != null -> R.string.nutrition_custom_progress
            goals != null -> R.string.nutrition_estimated_progress
            else -> R.string.nutrition_no_goals
        }))
        dailyProgress.macroProgress(R.string.nutrition_calories, totals.calories, goals?.calories)
        dailyProgress.macroProgress(R.string.nutrition_protein, totals.protein, goals?.protein)
        dailyProgress.macroProgress(R.string.nutrition_fat, totals.fat, goals?.fat)
        dailyProgress.macroProgress(R.string.nutrition_carbs, totals.carbs, goals?.carbs)
    }

    private fun LinearLayout.macroProgress(name: Int, eaten: Double, goal: Double?) {
        val label = getString(name)
        if (goal == null) {
            label(getString(R.string.nutrition_consumed, label, eaten))
            return
        }
        val remaining = goal - eaten
        val description = getString(
            if (remaining >= 0) R.string.nutrition_budget else R.string.nutrition_over_budget,
            label, eaten, goal, kotlin.math.abs(remaining)
        )
        label(description).apply {
            val spacing = (8 * resources.displayMetrics.density).toInt()
            setPadding(0, spacing, 0, 0)
        }
        addView(LinearProgressIndicator(this@FoodDiaryActivity).apply {
            max = 100
            progress = if (goal > 0) ((remaining / goal).coerceIn(0.0, 1.0) * max).roundToInt() else 0
            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(-1, -2))
    }

    private fun editGoals() {
        val fields = column()
        val values = fields.nutrientFields(diary.getGoals(userId) ?: estimatedGoals)
        form(R.string.nutrition_edit_goals, fields) {
            val goals = values.read() ?: return@form false
            if (goals.calories <= 0) {
                values.calories.error = getString(R.string.nutrition_positive)
                return@form false
            }
            diary.setGoals(userId, goals)
            showProgress()
            true
        }
    }

    private fun promptLookup(barcode: Boolean) {
        if (busy) return
        val fields = column()
        val query = fields.field(
            if (barcode) R.string.nutrition_barcode_number else R.string.nutrition_food_name,
            if (barcode) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT
        )
        form(if (barcode) R.string.nutrition_barcode else R.string.nutrition_search, fields,
            R.string.nutrition_lookup) {
            val value = query.text.toString().trim()
            if (barcode && !isBarcode(value) || !barcode && value.length !in 2..100) {
                query.error = getString(
                    if (barcode) R.string.nutrition_invalid_barcode else R.string.nutrition_invalid_query
                )
                return@form false
            }
            if (barcode) lookupBarcode(value) else search(value)
            true
        }
    }

    private fun lookupBarcode(barcode: String) {
        if (!isBarcode(barcode)) {
            notify(R.string.nutrition_invalid_barcode)
            return
        }
        lookup {
            scannedFood.text = barcode
            val food = diary.findBarcode(barcode)
            if (food == null) {
                notify(R.string.nutrition_not_found)
                editFood(null)
            } else {
                scannedFood.text = food.name
                editFood(food)
            }
        }
    }

    private fun search(query: String) = lookup {
        val foods = diary.search(query)
        if (foods.isEmpty()) {
            notify(R.string.nutrition_not_found)
            return@lookup
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.nutrition_usda)
            .setItems(foods.map { it.name }.toTypedArray()) { _, index -> editFood(foods[index]) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun lookup(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        status.setText(R.string.nutrition_loading)
        status.visibility = android.view.View.VISIBLE
        lifecycleScope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (_: NutritionRateLimitException) {
                notify(R.string.nutrition_rate_limit)
            } catch (_: Exception) {
                notify(R.string.nutrition_lookup_error)
            } finally {
                busy = false
                status.visibility = android.view.View.GONE
            }
        }
    }

    private fun editFood(food: FoodProductEntity?) {
        val fields = column()
        food?.source?.let { fields.label(getString(R.string.nutrition_source, it)) }
        val name = fields.field(R.string.nutrition_food_name, InputType.TYPE_CLASS_TEXT)
        name.setText(food?.name.orEmpty())
        val grams = fields.numberField(R.string.nutrition_grams, 100.0)
        fields.label(getString(R.string.nutrition_per_100))
        val values = fields.nutrientFields(
            food?.caloriesPer100g, food?.proteinPer100g, food?.carbohydratePer100g, food?.fatPer100g
        )
        val meal = android.widget.Spinner(this).apply {
            adapter = android.widget.ArrayAdapter(
                this@FoodDiaryActivity,
                android.R.layout.simple_spinner_dropdown_item,
                resources.getStringArray(R.array.nutrition_meals)
            )
            contentDescription = getString(R.string.nutrition_meal)
        }
        fields.addView(meal)
        val preview = column()
        val portion = preview.label("")
        val calories = preview.label("")
        val macros = preview.label("")
        val updatePreview = {
            val quantity = grams.number()?.takeIf { it > 0 && it <= 10_000 }
            val factor = quantity?.div(100.0)
            portion.text = getString(R.string.nutrition_portion_preview, displayNumber(quantity))
            calories.text = getString(
                R.string.nutrition_portion_calories, displayNumber(values.calories.amount(factor))
            )
            macros.text = getString(
                R.string.nutrition_portion_macros,
                displayNumber(values.protein.amount(factor)),
                displayNumber(values.carbs.amount(factor)),
                displayNumber(values.fat.amount(factor))
            )
        }
        listOf(grams, values.calories, values.protein, values.carbs, values.fat).forEach { field ->
            field.doAfterTextChanged { updatePreview() }
        }
        updatePreview()
        form(R.string.nutrition_log_food, fields, footer = preview) {
            val foodName = name.text.toString().trim()
            if (foodName.isEmpty()) {
                name.error = getString(R.string.nutrition_required)
                return@form false
            }
            val quantity = grams.readNumber(10_000.0) ?: return@form false
            if (quantity <= 0) {
                grams.error = getString(R.string.nutrition_positive)
                return@form false
            }
            val amounts = values.read() ?: return@form false
            val selectedMeal = MEALS[meal.selectedItemPosition.coerceAtLeast(0)]
            val product = food?.copy(name = foodName)
                ?: FoodProductEntity(name = foodName, updatedAt = System.currentTimeMillis())
            lifecycleScope.launch {
                try {
                    diary.log(userId, product, quantity, amounts, selectedMeal)
                    notify(R.string.nutrition_saved)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    notify(R.string.nutrition_save_error)
                }
            }
            true
        }
    }

    private fun form(
        title: Int,
        fields: LinearLayout,
        actionLabel: Int = R.string.nutrition_save,
        footer: LinearLayout? = null,
        save: () -> Boolean
    ) {
        val scroll = ScrollView(this).apply { addView(fields) }
        val body = if (footer == null) scroll else LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(footer, LinearLayout.LayoutParams(-1, -2))
        }
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setView(body)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(actionLabel, null)
            .show()
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (save()) dialog.dismiss()
        }
    }

    private fun format(nutrients: Nutrients) = getString(
        R.string.nutrition_totals, nutrients.calories, nutrients.protein, nutrients.carbs, nutrients.fat
    )

    private fun column() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val padding = (16 * resources.displayMetrics.density).toInt()
        setPadding(padding, padding, padding, padding)
    }

    private fun LinearLayout.label(value: String, size: Float = 16f) =
        TextView(this@FoodDiaryActivity).also {
            it.text = value
            it.textSize = size
            addView(it)
        }

    private fun LinearLayout.button(label: Int, click: () -> Unit) {
        addView(MaterialButton(this@FoodDiaryActivity).apply {
            setText(label)
            setOnClickListener { click() }
        }, LinearLayout.LayoutParams(-1, -2))
    }

    private fun LinearLayout.field(label: Int, type: Int) = EditText(this@FoodDiaryActivity).also {
        it.setSingleLine()
        it.inputType = type
        it.setHint(label)
        addView(it, LinearLayout.LayoutParams(-1, -2))
    }

    private fun LinearLayout.numberField(label: Int, value: Double?): EditText {
        val title = label(getString(label))
        return field(label, InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL).apply {
            id = android.view.View.generateViewId()
            title.labelFor = id
            hint = null
            if (value != null) setText(value.toBigDecimal().stripTrailingZeros().toPlainString())
        }
    }

    private fun LinearLayout.nutrientFields(goals: Nutrients?) =
        nutrientFields(goals?.calories, goals?.protein, goals?.carbs, goals?.fat)

    private fun LinearLayout.nutrientFields(
        calories: Double?, protein: Double?, carbs: Double?, fat: Double?
    ) = NutrientFields(
        numberField(R.string.nutrition_calories, calories),
        numberField(R.string.nutrition_protein, protein),
        numberField(R.string.nutrition_carbs, carbs),
        numberField(R.string.nutrition_fat, fat)
    )

    private fun displayNumber(value: Double?): String =
        value?.let { getString(R.string.nutrition_preview_number, it) } ?: "—"

    private fun EditText.number() = text.toString().trim().replace(',', '.').toDoubleOrNull()

    private fun EditText.amount(factor: Double?): Double? =
        number()?.takeIf { it.isFinite() && it >= 0 }?.let { value -> factor?.times(value) }

    private fun EditText.readNumber(maximum: Double): Double? {
        val number = number()
        if (number == null || number !in 0.0..maximum) {
            error = getString(R.string.nutrition_invalid_number, maximum)
            return null
        }
        return number
    }

    private inner class NutrientFields(
        val calories: EditText, val protein: EditText, val carbs: EditText, val fat: EditText
    ) {
        fun read(): Nutrients? {
            return Nutrients(
                calories.readNumber(10_000.0) ?: return null,
                protein.readNumber(1_000.0) ?: return null,
                carbs.readNumber(1_000.0) ?: return null,
                fat.readNumber(1_000.0) ?: return null
            )
        }
    }

    private fun notify(message: Int) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    private fun isBarcode(value: String) =
        value.length in setOf(8, 12, 13, 14) && value.all { it in '0'..'9' }

    companion object {
        const val EXTRA_BARCODE = "com.example.munch.FOOD_BARCODE"
        private const val EXTRA_HANDLED = "com.example.munch.FOOD_BARCODE_HANDLED"
        private val MEALS = listOf("breakfast", "lunch", "dinner", "snack")
    }
}
