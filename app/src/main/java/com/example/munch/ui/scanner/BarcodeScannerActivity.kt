package com.example.munch.ui.scanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.munch.MunchApplication
import com.example.munch.R
import com.example.munch.databinding.ActivityBarcodeScannerBinding
import com.example.munch.ui.main.MainActivity
import com.example.munch.ui.nutrition.FoodDiaryActivity
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** CameraX + ML Kit scanner. A successful scan is saved to Room through the ViewModel. */
class BarcodeScannerActivity : AppCompatActivity() {
    private lateinit var binding: ActivityBarcodeScannerBinding
    private val signedInUserId: Long by lazy {
        intent.getLongExtra(MainActivity.EXTRA_USER_ID, -1L)
    }
    private val viewModel: BarcodeScannerViewModel by viewModels {
        BarcodeScannerViewModel.Factory(
            (application as MunchApplication).container,
            signedInUserId
        )
    }
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val barcodeAccepted = AtomicBoolean(false)
    private var cameraProvider: ProcessCameraProvider? = null
    private var cameraStartRequested = false
    private var cameraPermissionRequested = false
    private var cameraStartFailed = false

    private var barcodeScanner: BarcodeScanner? = null

    private fun getBarcodeScanner(): BarcodeScanner {
        return barcodeScanner ?: run {
            val options = BarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                    Barcode.FORMAT_UPC_A,
                    Barcode.FORMAT_UPC_E,
                    Barcode.FORMAT_EAN_8,
                    Barcode.FORMAT_EAN_13,
                    Barcode.FORMAT_CODE_128
                )
                .build()
            BarcodeScanning.getClient(options).also { barcodeScanner = it }
        }
    }

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera() else showCameraPermissionRequired()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        cameraPermissionRequested = savedInstanceState?.getBoolean(STATE_PERMISSION_REQUESTED) ?: false
        if (signedInUserId <= 0L) {
            finish()
            return
        }
        binding = ActivityBarcodeScannerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val basePadding = (16 * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(
                basePadding + bars.left,
                basePadding + bars.top,
                basePadding + bars.right,
                basePadding + bars.bottom
            )
            insets
        }

        binding.buttonScannerBack.setOnClickListener { finish() }
        binding.buttonGrantCamera.setOnClickListener { requestCameraPermission() }
        binding.buttonLookupFood.setOnClickListener {
            val scan = viewModel.state.value.lastScan ?: return@setOnClickListener
            if (intent.getBooleanExtra(EXTRA_RETURN_BARCODE, false)) {
                setResult(RESULT_OK, Intent().putExtra(FoodDiaryActivity.EXTRA_BARCODE, scan.barcode))
                finish()
            } else {
                startActivity(Intent(this, FoodDiaryActivity::class.java)
                    .putExtra(FoodDiaryActivity.EXTRA_BARCODE, scan.barcode))
            }
        }
        binding.buttonScanAgain.setOnClickListener {
            cameraProvider?.unbindAll()
            cameraStartRequested = false
            barcodeAccepted.set(false)
            viewModel.prepareForNextScan()
            startCamera()
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }

        if (viewModel.state.value.lastScan != null) barcodeAccepted.set(true)
        if (hasCameraPermission()) {
            if (!barcodeAccepted.get()) startCamera()
        } else {
            showCameraPermissionRequired()
        }
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun requestCameraPermission() {
        if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            AlertDialog.Builder(this)
                .setTitle(R.string.camera_permission_title)
                .setMessage(R.string.camera_permission_rationale)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.camera_permission_continue) { _, _ ->
                    launchCameraPermissionRequest()
                }
                .show()
        } else {
            launchCameraPermissionRequest()
        }
    }

    private fun launchCameraPermissionRequest() {
        cameraPermissionRequested = true
        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    private fun showCameraPermissionRequired() {
        binding.cameraPreview.visibility = View.INVISIBLE
        binding.scanFrame.visibility = View.GONE
        binding.buttonGrantCamera.visibility = View.VISIBLE
        binding.buttonScanAgain.visibility = View.GONE
        binding.textScannerStatus.setText(R.string.camera_permission_required)

        if (cameraPermissionRequested &&
            !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) &&
            !hasCameraPermission()
        ) {
            // The button remains available for the first request. If Android has permanently
            // denied access, direct the user to the app settings instead of looping requests.
            binding.buttonGrantCamera.setOnClickListener {
                if (!cameraPermissionRequested || shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
                    launchCameraPermissionRequest()
                } else {
                    AlertDialog.Builder(this)
                        .setTitle(R.string.camera_permission_title)
                        .setMessage(R.string.camera_permission_settings)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(R.string.open_settings) { _, _ ->
                            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = android.net.Uri.fromParts("package", packageName, null)
                            })
                        }
                        .show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized && hasCameraPermission() &&
            !cameraStartRequested && !barcodeAccepted.get()
        ) {
            startCamera()
        }
    }

    private fun startCamera() {
        if (cameraStartRequested) return
        if (!hasCameraPermission()) {
            showCameraPermissionRequired()
            return
        }
        binding.cameraPreview.visibility = View.VISIBLE
        binding.scanFrame.visibility = View.VISIBLE
        binding.buttonGrantCamera.visibility = View.GONE
        binding.textScannerStatus.setText(R.string.scanner_point_at_barcode)
        binding.buttonGrantCamera.text = getString(R.string.grant_camera_permission)
        cameraStartFailed = false
        cameraStartRequested = true

        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                cameraProvider = provider

                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(binding.cameraPreview.surfaceProvider)
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                            if (barcodeAccepted.get()) imageProxy.close()
                            else analyzeImage(imageProxy)
                        }
                    }

                provider.unbindAll()
                provider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageAnalysis
                )
            } catch (_: Exception) {
                cameraStartRequested = false
                cameraStartFailed = true
                binding.textScannerStatus.setText(R.string.scanner_camera_unavailable)
                binding.buttonGrantCamera.text = getString(R.string.scanner_retry_camera)
                binding.buttonGrantCamera.visibility = View.VISIBLE
                binding.buttonGrantCamera.setOnClickListener { startCamera() }
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun analyzeImage(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        val inputImage = InputImage.fromMediaImage(
            mediaImage,
            imageProxy.imageInfo.rotationDegrees
        )
        try {
            getBarcodeScanner().process(inputImage)
                .addOnSuccessListener { barcodes ->
                    val barcode = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }
                    val value = barcode?.rawValue
                    if (barcode != null && value != null && barcodeAccepted.compareAndSet(false, true)) {
                        val format = readableFormat(barcode.format)
                        runOnUiThread {
                            cameraProvider?.unbindAll()
                            cameraStartRequested = false
                            viewModel.saveBarcode(value, format)
                        }
                    }
                }
                .addOnCompleteListener {
                    imageProxy.close()
                }
        } catch (_: Exception) {
            imageProxy.close()
        }
    }

    private fun readableFormat(format: Int): String = when (format) {
        Barcode.FORMAT_UPC_A -> "UPC-A"
        Barcode.FORMAT_UPC_E -> "UPC-E"
        Barcode.FORMAT_EAN_8 -> "EAN-8"
        Barcode.FORMAT_EAN_13 -> "EAN-13"
        Barcode.FORMAT_CODE_128 -> "CODE-128"
        else -> "Other"
    }

    private fun render(state: BarcodeScannerUiState) {
        binding.textScannerStatus.text = when {
            !hasCameraPermission() -> getString(R.string.camera_permission_required)
            cameraStartFailed -> getString(R.string.scanner_camera_unavailable)
            state.isSaving -> getString(R.string.scanner_saving)
            state.errorMessage != null -> state.errorMessage
            state.lastScan != null -> getString(R.string.scanner_saved)
            else -> getString(R.string.scanner_point_at_barcode)
        }

        binding.buttonLookupFood.visibility = if (state.lastScan == null) View.GONE else View.VISIBLE
        binding.cardScanResult.visibility = if (state.lastScan == null) View.GONE else View.VISIBLE
        binding.textBarcodeValue.text = state.lastScan?.barcode.orEmpty()
        binding.textBarcodeFormat.text = state.lastScan?.format.orEmpty()
        binding.buttonScanAgain.visibility =
            if (state.lastScan != null || state.errorMessage != null) View.VISIBLE else View.GONE
        binding.textRecentScans.text = if (state.recentScans.isEmpty()) {
            getString(R.string.scanner_no_history)
        } else {
            state.recentScans.take(5).joinToString("\n") { scan ->
                "${scan.barcode}  ·  ${scan.format}"
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(STATE_PERMISSION_REQUESTED, cameraPermissionRequested)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        cameraProvider?.unbindAll()
        barcodeScanner?.close()
        cameraExecutor.shutdown()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_RETURN_BARCODE = "com.example.munch.RETURN_FOOD_BARCODE"
        private const val STATE_PERMISSION_REQUESTED = "camera_permission_requested"
    }
}
