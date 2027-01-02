package com.upbhulekh.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.location.LocationManagerCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.upbhulekh.app.data.GpsLandHelper
import com.upbhulekh.app.data.GpsStampData
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

private data class GeocodedPlace(
    val fullAddress: String,
    val localitySuggestion: String?
)

/**
 * HYBRID GPS Land Camera — stamps translucent Hindi land/GPS card onto a photo
 * captured via the system camera app (`ActivityResultContracts.TakePicture`).
 *
 * Uses zero `CAMERA` permission (only `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`).
 */
@Composable
fun GpsLandCameraScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var village by rememberSaveable { mutableStateOf("") }
    var khata by rememberSaveable { mutableStateOf("") }
    var gata by rememberSaveable { mutableStateOf("") }
    var area by rememberSaveable { mutableStateOf("") }
    var owner by rememberSaveable { mutableStateOf("") }

    // Non-null rememberSaveable primitives survive camera process death & rotation.
    var savedHasLocation by rememberSaveable { mutableStateOf(false) }
    var savedLat by rememberSaveable { mutableStateOf(0.0) }
    var savedLon by rememberSaveable { mutableStateOf(0.0) }
    var savedAccuracy by rememberSaveable { mutableFloatStateOf(0f) }
    var savedTimeMs by rememberSaveable { mutableLongStateOf(0L) }
    var addressText by rememberSaveable { mutableStateOf("") }

    // Upright compass heading (live sensor + frozen snapshot on shutter tap).
    var liveHeadingDeg by remember { mutableFloatStateOf(Float.NaN) }
    var hasCompassSensor by remember { mutableStateOf(true) }
    var frozenHasHeading by rememberSaveable { mutableStateOf(false) }
    var frozenHeadingDeg by rememberSaveable { mutableFloatStateOf(0f) }

    var locationEnabled by remember { mutableStateOf(isLocationEnabled(context)) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var pendingCaptureAfterPerm by rememberSaveable { mutableStateOf(false) }

    var fetchingLoc by remember { mutableStateOf(false) }
    var processingPhoto by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var pendingPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var savedPhotos by remember { mutableStateOf(listGpsPhotos(context)) }
    var previewFilePath by rememberSaveable { mutableStateOf<String?>(null) }

    // Retained ONLY when a photo was captured without a GPS fix, for optional re-stamp.
    var pendingRestampSourcePath by rememberSaveable { mutableStateOf<String?>(null) }
    var lastUnstampedOutputPath by rememberSaveable { mutableStateOf<String?>(null) }
    var lastCaptureHadGps by rememberSaveable { mutableStateOf(true) }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun currentSavedFix(headingOverride: Float? = null): GpsStampData? {
        if (!savedHasLocation || !GpsLandHelper.isValidCoordinate(savedLat, savedLon)) return null
        val heading = headingOverride?.takeIf { it.isFinite() && !it.isNaN() }
            ?: liveHeadingDeg.takeIf { it.isFinite() && !it.isNaN() }
        return GpsStampData(
            latitude = savedLat,
            longitude = savedLon,
            accuracyMeters = savedAccuracy,
            timeMs = savedTimeMs,
            headingDeg = heading
        )
    }

    suspend fun applyLocationFix(loc: Location): GpsStampData {
        val fixTime = loc.time.takeIf { it > 0L } ?: System.currentTimeMillis()
        savedLat = loc.latitude
        savedLon = loc.longitude
        savedAccuracy = loc.accuracy
        savedTimeMs = fixTime
        savedHasLocation = GpsLandHelper.isValidCoordinate(loc.latitude, loc.longitude)

        val place = withTimeoutOrNull(3_500L) {
            reverseGeocode(context, loc.latitude, loc.longitude)
        }
        val nextAddr = place?.fullAddress
        if (!nextAddr.isNullOrBlank()) {
            addressText = nextAddr
        }
        if (village.isBlank() && !place?.localitySuggestion.isNullOrBlank()) {
            village = place!!.localitySuggestion!!
        }
        statusMsg = "लोकेशन प्राप्त: ${GpsLandHelper.accuracyLabelHi(loc.accuracy)}"
        return GpsStampData(
            latitude = loc.latitude,
            longitude = loc.longitude,
            accuracyMeters = loc.accuracy,
            timeMs = fixTime,
            headingDeg = liveHeadingDeg.takeIf { it.isFinite() && !it.isNaN() }
        )
    }

    fun refreshLocation() {
        locationEnabled = isLocationEnabled(context)
        if (!hasLocationPermission()) return
        if (!locationEnabled) {
            statusMsg = "फ़ोन की GPS लोकेशन बंद है — कृपया चालू करें।"
            return
        }
        scope.launch {
            fetchingLoc = true
            statusMsg = "GPS लोकेशन प्राप्त हो रही है..."
            val loc = fetchBestLocation(context)
            if (loc != null) {
                applyLocationFix(loc)
            } else {
                statusMsg = "लोकेशन नहीं मिली — कृपया GPS चालू करें और खुले स्थान पर प्रयास करें।"
            }
            fetchingLoc = false
        }
    }

    val locationSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val enabled = result.resultCode == Activity.RESULT_OK || isLocationEnabled(context)
        locationEnabled = enabled
        if (enabled && hasLocationPermission() && !fetchingLoc) {
            refreshLocation()
        }
    }

    fun promptEnableLocation() {
        val settingsReq = LocationSettingsRequest.Builder()
            .addLocationRequest(
                LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L).build()
            )
            .setAlwaysShow(true)
            .build()
        LocationServices.getSettingsClient(context)
            .checkLocationSettings(settingsReq)
            .addOnSuccessListener {
                locationEnabled = true
                if (hasLocationPermission() && !fetchingLoc) refreshLocation()
            }
            .addOnFailureListener { ex ->
                if (ex is ResolvableApiException) {
                    try {
                        locationSettingsLauncher.launch(
                            IntentSenderRequest.Builder(ex.resolution).build()
                        )
                    } catch (_: Exception) {
                        safeStartActivity(
                            context,
                            Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS),
                            "लोकेशन सेटिंग नहीं खुल सकी।"
                        )
                    }
                } else {
                    safeStartActivity(
                        context,
                        Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS),
                        "लोकेशन सेटिंग नहीं खुल सकी।"
                    )
                }
            }
    }

    // Upright camera compass: TYPE_ROTATION_VECTOR with fallback to ACCELEROMETER + MAGNETIC_FIELD.
    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = if (rotationSensor == null) sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null
        val magSensor = if (rotationSensor == null) sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) else null
        hasCompassSensor = rotationSensor != null || (accelSensor != null && magSensor != null)

        val rotMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)
        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasGravity = false
        var hasGeo = false

        fun updateHeadingFromMatrix() {
            // Phone is held upright while photographing, so remap X -> X and Z -> Y.
            SensorManager.remapCoordinateSystem(
                rotMatrix,
                SensorManager.AXIS_X,
                SensorManager.AXIS_Z,
                remappedMatrix
            )
            SensorManager.getOrientation(remappedMatrix, orientationAngles)
            val rawDeg = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
            val normalized = GpsLandHelper.normalizeAzimuthDeg(rawDeg)
            if (GpsLandHelper.shouldUpdateHeading(liveHeadingDeg, normalized)) {
                liveHeadingDeg = normalized
            }
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                        updateHeadingFromMatrix()
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, minOf(event.values.size, 3))
                        hasGravity = true
                        if (hasGeo && SensorManager.getRotationMatrix(rotMatrix, null, gravity, geomagnetic)) {
                            updateHeadingFromMatrix()
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomagnetic, 0, minOf(event.values.size, 3))
                        hasGeo = true
                        if (hasGravity && SensorManager.getRotationMatrix(rotMatrix, null, gravity, geomagnetic)) {
                            updateHeadingFromMatrix()
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (sm != null) {
            if (rotationSensor != null) {
                sm.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            } else if (accelSensor != null && magSensor != null) {
                sm.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
                sm.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
            }
        }
        onDispose {
            sm?.unregisterListener(listener)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val enabled = isLocationEnabled(context)
                val justEnabled = !locationEnabled && enabled
                locationEnabled = enabled
                if (justEnabled && hasLocationPermission() && !fetchingLoc) {
                    refreshLocation()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val rawFile = pendingPhotoPath?.let { File(it) }
        pendingPhotoPath = null
        val capturedHeading = if (frozenHasHeading) {
            frozenHeadingDeg
        } else {
            liveHeadingDeg.takeIf { it.isFinite() && !it.isNaN() }
        }
        frozenHasHeading = false
        frozenHeadingDeg = 0f

        if (!success || rawFile == null || !rawFile.exists() || rawFile.length() == 0L) {
            runCatching { rawFile?.delete() }
            statusMsg = "फ़ोटो कैप्चर रद्द हुआ।"
            return@rememberLauncherForActivityResult
        }

        scope.launch {
            processingPhoto = true
            statusMsg = "फ़ोटो पर GPS विवरण अंकित हो रहा है..."
            var fix = currentSavedFix(capturedHeading)
            // One quick rescue attempt on return if fix was still missing during capture.
            if (fix == null && hasLocationPermission() && isLocationEnabled(context)) {
                locationEnabled = true
                val rescued = withTimeoutOrNull(5_000L) { fetchBestLocation(context) }
                if (rescued != null) {
                    fix = applyLocationFix(rescued).copy(headingDeg = capturedHeading)
                }
            }

            val outFile = withContext(Dispatchers.IO) {
                stampAndSavePhoto(
                    context = context,
                    sourceFile = rawFile,
                    village = village.trim(),
                    khata = khata.trim(),
                    gata = gata.trim(),
                    area = area.trim(),
                    owner = owner.trim(),
                    gpsFix = fix,
                    address = addressText
                )
            }
            processingPhoto = false

            if (outFile != null) {
                savedPhotos = listGpsPhotos(context)
                previewFilePath = outFile.absolutePath
                if (fix != null) {
                    pendingRestampSourcePath?.let { prev -> runCatching { File(prev).delete() } }
                    pendingRestampSourcePath = null
                    lastUnstampedOutputPath = null
                    lastCaptureHadGps = true
                    runCatching { rawFile.delete() }
                    statusMsg = "GPS लैंड फ़ोटो सुरक्षित सेव हो गई।"
                } else {
                    pendingRestampSourcePath?.let { prev ->
                        if (prev != rawFile.absolutePath) runCatching { File(prev).delete() }
                    }
                    pendingRestampSourcePath = rawFile.absolutePath
                    lastUnstampedOutputPath = outFile.absolutePath
                    lastCaptureHadGps = false
                    statusMsg = "फ़ोटो सेव हुई, पर GPS उपलब्ध नहीं था। GPS मिलने पर नीचे 'दोबारा स्टैम्प करें' दबाएं।"
                }
                Toast.makeText(context, statusMsg, Toast.LENGTH_SHORT).show()
            } else {
                runCatching { rawFile.delete() }
                statusMsg = "फ़ोटो प्रोसेस नहीं हो सकी। कृपया फिर प्रयास करें।"
            }
        }
    }

    fun launchSystemCameraNow() {
        val tmpDir = File(context.filesDir, "tmp_camera").apply { mkdirs() }
        val tmpFile = File(tmpDir, "raw_${System.currentTimeMillis()}.jpg")
        val uri = try {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tmpFile)
        } catch (e: Exception) {
            statusMsg = "कैमरा शुरू नहीं हो सका: ${e.message}"
            return
        }
        pendingPhotoPath = tmpFile.absolutePath
        // Freeze upright compass heading right before opening the external camera app.
        if (liveHeadingDeg.isFinite() && !liveHeadingDeg.isNaN()) {
            frozenHasHeading = true
            frozenHeadingDeg = liveHeadingDeg
        } else {
            frozenHasHeading = false
            frozenHeadingDeg = 0f
        }
        try {
            cameraLauncher.launch(uri)
        } catch (_: Exception) {
            pendingPhotoPath = null
            frozenHasHeading = false
            frozenHeadingDeg = 0f
            runCatching { tmpFile.delete() }
            statusMsg = "इस डिवाइस पर कैमरा ऐप उपलब्ध नहीं है।"
        }
    }

    fun fetchAndLaunchCamera() {
        locationEnabled = isLocationEnabled(context)
        if (!savedHasLocation && !fetchingLoc && hasLocationPermission() && locationEnabled) {
            scope.launch {
                fetchingLoc = true
                statusMsg = "कैमरा खुलने से पहले GPS लोकेशन प्राप्त हो रही है..."
                val loc = fetchBestLocation(context)
                if (loc != null) {
                    applyLocationFix(loc)
                } else {
                    statusMsg = "GPS अभी नहीं मिला — कैमरा खुल रहा है (बाद में री-स्टैम्प कर सकते हैं)।"
                }
                fetchingLoc = false
                launchSystemCameraNow()
            }
        } else {
            launchSystemCameraNow()
        }
    }

    fun restampFromLatestGps() {
        val sourcePath = pendingRestampSourcePath ?: return
        val sourceFile = File(sourcePath)
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            pendingRestampSourcePath = null
            lastUnstampedOutputPath = null
            statusMsg = "री-स्टैम्प के लिए मूल फ़ोटो उपलब्ध नहीं है।"
            return
        }
        if (!hasLocationPermission()) {
            statusMsg = "पहले GPS लोकेशन अनुमति दें।"
            return
        }
        locationEnabled = isLocationEnabled(context)
        if (!locationEnabled) {
            promptEnableLocation()
            return
        }
        scope.launch {
            fetchingLoc = true
            statusMsg = "नवीनतम GPS लोकेशन ली जा रही है..."
            val loc = fetchBestLocation(context)
            val fix = if (loc != null) applyLocationFix(loc) else currentSavedFix()
            fetchingLoc = false
            if (fix == null) {
                statusMsg = "अभी भी GPS नहीं मिला — खुले स्थान पर पुनः प्रयास करें।"
                return@launch
            }
            processingPhoto = true
            statusMsg = "फ़ोटो पर GPS विवरण दोबारा अंकित हो रहा है..."
            val oldOutput = lastUnstampedOutputPath?.let { File(it) }
            val outFile = withContext(Dispatchers.IO) {
                stampAndSavePhoto(
                    context = context,
                    sourceFile = sourceFile,
                    village = village.trim(),
                    khata = khata.trim(),
                    gata = gata.trim(),
                    area = area.trim(),
                    owner = owner.trim(),
                    gpsFix = fix,
                    address = addressText
                )
            }
            processingPhoto = false
            if (outFile != null) {
                runCatching { oldOutput?.delete() }
                runCatching { sourceFile.delete() }
                pendingRestampSourcePath = null
                lastUnstampedOutputPath = null
                lastCaptureHadGps = true
                previewFilePath = outFile.absolutePath
                savedPhotos = listGpsPhotos(context)
                statusMsg = "GPS विवरण सफलतापूर्वक दोबारा स्टैम्प हो गया।"
                Toast.makeText(context, statusMsg, Toast.LENGTH_SHORT).show()
            } else {
                statusMsg = "फ़ोटो दोबारा प्रोसेस नहीं हो सकी।"
            }
        }
    }

    val locPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val openCameraNext = pendingCaptureAfterPerm
        pendingCaptureAfterPerm = false
        if (ok) {
            permissionDenied = false
            locationEnabled = isLocationEnabled(context)
            if (openCameraNext) {
                fetchAndLaunchCamera()
            } else {
                refreshLocation()
            }
        } else {
            permissionDenied = true
            statusMsg = "GPS लोकेशन अनुमति नहीं मिली — नीचे से बिना GPS के भी फ़ोटो ले सकते हैं।"
            Toast.makeText(context, "कृपया लोकेशन अनुमति दें।", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        locationEnabled = isLocationEnabled(context)
        if (hasLocationPermission() && locationEnabled && !savedHasLocation) {
            refreshLocation()
        }
    }

    val savedFix = currentSavedFix()
    val previewFile = previewFilePath?.let { path -> File(path).takeIf { it.exists() } }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("GPS लैंड कैमरा", onBack) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "भूमि विवरण (फ़ोटो पर स्टैम्प होगा)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = village, onValueChange = { village = it },
                        label = { Text("ग्राम (Village)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = khata, onValueChange = { khata = it },
                            label = { Text("खाता") }, singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = gata, onValueChange = { gata = it },
                            label = { Text("गाटा/खसरा") }, singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = area, onValueChange = { area = it },
                            label = { Text("क्षेत्रफल (हे.)") }, singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = owner, onValueChange = { owner = it },
                            label = { Text("खातेदार नाम") }, singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "लाइव GPS स्थिति",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            enabled = !fetchingLoc,
                            onClick = {
                                if (hasLocationPermission()) {
                                    refreshLocation()
                                } else {
                                    pendingCaptureAfterPerm = false
                                    locPermLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            }
                        ) {
                            Text(if (hasLocationPermission()) "↻ GPS रिफ्रेश" else "GPS अनुमति दें")
                        }
                    }

                    if (savedFix != null) {
                        Text(
                            "निर्देशांक: ${GpsLandHelper.formatDecimal(savedFix.latitude, savedFix.longitude)}",
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "DMS: ${GpsLandHelper.toDms(savedFix.latitude, true)}  ${GpsLandHelper.toDms(savedFix.longitude, false)}",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val headingLabel = savedFix.headingDeg?.let { GpsLandHelper.compassDirectionHi(it) }
                            ?: if (hasCompassSensor) "उपलब्ध नहीं" else "कम्पास सेंसर नहीं"
                        Text(
                            "सटीकता: ${GpsLandHelper.accuracyLabelHi(savedFix.accuracyMeters)} • दिशा: $headingLabel",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (addressText.isNotBlank()) {
                            Text("पता: $addressText", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        val headingLabel = liveHeadingDeg.takeIf { it.isFinite() && !it.isNaN() }
                            ?.let { GpsLandHelper.compassDirectionHi(it) }
                        Text(
                            "अभी GPS लोकेशन लोड नहीं हुई है।" +
                                if (headingLabel != null) " • लाइव दिशा: $headingLabel" else "",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!locationEnabled && hasLocationPermission()) {
                        Text(
                            "फ़ोन की GPS / लोकेशन सेवा बंद है। सही निर्देशांक के लिए इसे चालू करें।",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                        OutlinedButton(
                            onClick = { promptEnableLocation() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("GPS / लोकेशन चालू करें")
                        }
                    }

                    if (fetchingLoc || processingPhoto) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(statusMsg ?: "प्रोसेसिंग...", fontSize = 12.sp)
                        }
                    } else if (statusMsg != null) {
                        Text(statusMsg!!, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }

                    Spacer(Modifier.height(4.dp))
                    Button(
                        enabled = !processingPhoto && !fetchingLoc,
                        onClick = {
                            if (!hasLocationPermission()) {
                                pendingCaptureAfterPerm = true
                                locPermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            } else {
                                fetchAndLaunchCamera()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
                    ) {
                        Text(
                            if (fetchingLoc) "GPS प्राप्त हो रहा है..." else "कैमरा खोलें व GPS फ़ोटो लें",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if ((permissionDenied && !hasLocationPermission()) || (!locationEnabled && !savedHasLocation && hasLocationPermission())) {
                        OutlinedButton(
                            enabled = !processingPhoto && !fetchingLoc,
                            onClick = { launchSystemCameraNow() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("बिना GPS के फ़ोटो लें")
                        }
                    }
                }
            }

            previewFile?.let { file ->
                val bmp = remember(file.absolutePath, file.lastModified()) {
                    runCatching {
                        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                        BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
                    }.getOrNull()
                }
                if (bmp != null) {
                    GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("अंतिम कैप्चर की गई फ़ोटो", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Image(
                                bitmap = bmp,
                                contentDescription = "GPS लैंड फ़ोटो",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            )
                            if (!lastCaptureHadGps && pendingRestampSourcePath != null && file.absolutePath == lastUnstampedOutputPath) {
                                OutlinedButton(
                                    enabled = !fetchingLoc && !processingPhoto,
                                    onClick = { restampFromLatestGps() },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("नवीनतम GPS से दोबारा स्टैम्प करें")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { shareGpsPhoto(context, file) }) {
                                    Text("शेयर करें")
                                }
                                OutlinedButton(onClick = {
                                    if (file.delete()) {
                                        if (lastUnstampedOutputPath == file.absolutePath) {
                                            pendingRestampSourcePath?.let { prev ->
                                                runCatching { File(prev).delete() }
                                            }
                                            pendingRestampSourcePath = null
                                            lastUnstampedOutputPath = null
                                            lastCaptureHadGps = true
                                        }
                                        previewFilePath = null
                                        savedPhotos = listGpsPhotos(context)
                                    }
                                }) { Text("हटाएं") }
                            }
                        }
                    }
                }
            }

            if (savedPhotos.isNotEmpty()) {
                Text(
                    "सेव GPS फ़ोटो (${savedPhotos.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                savedPhotos.take(12).forEach { file ->
                    GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(file.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(
                                    SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.US).format(Date(file.lastModified())),
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { previewFilePath = file.absolutePath }) { Text("देखें") }
                            Spacer(Modifier.width(2.dp))
                            TextButton(onClick = { shareGpsPhoto(context, file) }) { Text("शेयर") }
                        }
                    }
                }
            }

            GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Text(
                    GpsLandHelper.DISCLAIMER_HI,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

private fun isLocationEnabled(context: Context): Boolean {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
    return LocationManagerCompat.isLocationEnabled(lm)
}

private fun gpsPhotosDir(context: Context): File =
    File(context.filesDir, "gps_land_photos").apply { mkdirs() }

private fun listGpsPhotos(context: Context): List<File> =
    gpsPhotosDir(context)
        .listFiles()
        ?.filter { it.isFile && it.name.endsWith(".jpg", ignoreCase = true) }
        ?.sortedByDescending { it.lastModified() }
        .orEmpty()

private fun shareGpsPhoto(context: Context, file: File) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "GPS लैंड रिकॉर्ड फ़ोटो — UP Info Hub")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        safeStartActivity(context, Intent.createChooser(intent, "GPS फ़ोटो शेयर करें"))
    } catch (_: Exception) {
        Toast.makeText(context, "फ़ोटो शेयर नहीं हो सकी।", Toast.LENGTH_SHORT).show()
    }
}

/**
 * 3-tier location acquisition:
 *  1) Fused getCurrentLocation(HIGH_ACCURACY) with 7s timeout
 *  2) Single-shot requestLocationUpdates(HIGH_ACCURACY, maxUpdates=1) on Main Looper with 8s timeout
 *  3) Fused lastLocation, then framework LocationManager getLastKnownLocation (GPS / NETWORK)
 */
@SuppressLint("MissingPermission")
private suspend fun fetchBestLocation(context: Context): Location? {
    val client = LocationServices.getFusedLocationProviderClient(context)

    val tier1 = withTimeoutOrNull(7_000L) {
        suspendCancellableCoroutine<Location?> { cont ->
            val cts = CancellationTokenSource()
            cont.invokeOnCancellation { cts.cancel() }
            client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
        }
    }
    if (tier1 != null && GpsLandHelper.isValidCoordinate(tier1.latitude, tier1.longitude)) {
        return tier1
    }

    val tier2 = withTimeoutOrNull(8_000L) {
        suspendCancellableCoroutine<Location?> { cont ->
            val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L)
                .setMaxUpdates(1)
                .build()
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    client.removeLocationUpdates(this)
                    if (cont.isActive) cont.resume(result.lastLocation)
                }
            }
            cont.invokeOnCancellation { client.removeLocationUpdates(callback) }
            try {
                client.requestLocationUpdates(req, callback, Looper.getMainLooper())
                    .addOnFailureListener {
                        client.removeLocationUpdates(callback)
                        if (cont.isActive) cont.resume(null)
                    }
            } catch (_: Exception) {
                client.removeLocationUpdates(callback)
                if (cont.isActive) cont.resume(null)
            }
        }
    }
    if (tier2 != null && GpsLandHelper.isValidCoordinate(tier2.latitude, tier2.longitude)) {
        return tier2
    }

    val fusedLast = withTimeoutOrNull(3_000L) {
        suspendCancellableCoroutine<Location?> { cont ->
            client.lastLocation
                .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
        }
    }
    if (fusedLast != null && GpsLandHelper.isValidCoordinate(fusedLast.latitude, fusedLast.longitude)) {
        return fusedLast
    }

    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val gpsLast = runCatching { lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
    val netLast = runCatching { lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()
    return listOfNotNull(gpsLast, netLast)
        .filter { GpsLandHelper.isValidCoordinate(it.latitude, it.longitude) }
        .maxByOrNull { it.time }
}

@Suppress("DEPRECATION")
private suspend fun reverseGeocode(context: Context, lat: Double, lon: Double): GeocodedPlace? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(context, Locale("hi", "IN"))
    return try {
        val addr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine<android.location.Address?> { cont ->
                geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<android.location.Address>) {
                        if (cont.isActive) cont.resume(addresses.firstOrNull())
                    }
                    override fun onError(errorMessage: String?) {
                        if (cont.isActive) cont.resume(null)
                    }
                })
            }
        } else {
            withContext(Dispatchers.IO) {
                geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
            }
        } ?: return null

        val fullLine = addr.getAddressLine(0).orEmpty()
        GeocodedPlace(
            fullAddress = fullLine,
            localitySuggestion = GpsLandHelper.extractLocalitySuggestion(
                subLocality = addr.subLocality,
                locality = addr.locality,
                subAdminArea = addr.subAdminArea,
                addressLine = fullLine
            )
        )
    } catch (_: Exception) {
        null
    }
}

internal fun computeInSampleSize(width: Int, height: Int, maxEdge: Int = 2048): Int {
    var sample = 1
    val largest = maxOf(width, height)
    while (largest / sample > maxEdge) {
        sample *= 2
    }
    return sample
}

private fun stampAndSavePhoto(
    context: Context,
    sourceFile: File,
    village: String,
    khata: String,
    gata: String,
    area: String,
    owner: String,
    gpsFix: GpsStampData?,
    address: String
): File? {
    var raw: Bitmap? = null
    var rotated: Bitmap? = null
    var scaled: Bitmap? = null
    var working: Bitmap? = null
    return try {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceFile.absolutePath, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null
        val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, 2048)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val rawBmp = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts) ?: return null
        raw = rawBmp

        val exifIn = runCatching { ExifInterface(sourceFile.absolutePath) }.getOrNull()
        val orientation = exifIn?.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        ) ?: ExifInterface.ORIENTATION_NORMAL
        val rot = rotateBitmap(rawBmp, orientation)
        rotated = rot
        if (rot !== rawBmp) {
            rawBmp.recycle()
            raw = null
        }

        val maxDim = 1600f
        val scale = minOf(1f, maxDim / maxOf(rot.width, rot.height).toFloat())
        val targetW = (rot.width * scale).toInt().coerceAtLeast(1)
        val targetH = (rot.height * scale).toInt().coerceAtLeast(1)
        val scl = if (maxOf(rot.width, rot.height) > maxDim.toInt()) {
            Bitmap.createScaledBitmap(rot, targetW, targetH, true)
        } else {
            rot
        }
        scaled = scl
        val wrk = scl.copy(Bitmap.Config.ARGB_8888, true) ?: return null
        working = wrk
        if (scl !== rot && scl !== wrk) {
            scl.recycle()
            scaled = null
        }
        if (rot !== wrk) {
            rot.recycle()
            rotated = null
        }

        val canvas = Canvas(wrk)
        val pad = (wrk.width * 0.03f).coerceAtLeast(16f)
        val titleSize = (wrk.width * 0.032f).coerceIn(22f, 44f)
        val bodySize = (wrk.width * 0.025f).coerceIn(17f, 34f)
        val lineGap = bodySize * 1.38f

        val nowText = SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.US).format(Date())
        val lines = buildList {
            if (village.isNotBlank()) add("ग्राम: $village")
            val landMeta = listOfNotNull(
                khata.takeIf { it.isNotBlank() }?.let { "खाता: $it" },
                gata.takeIf { it.isNotBlank() }?.let { "गाटा: $it" },
                area.takeIf { it.isNotBlank() }?.let { "क्षेत्रफल: $it हे." }
            ).joinToString("  •  ")
            if (landMeta.isNotBlank()) add(landMeta)
            if (owner.isNotBlank()) add("खातेदार: $owner")
            if (gpsFix != null && GpsLandHelper.isValidCoordinate(gpsFix.latitude, gpsFix.longitude)) {
                add(GpsLandHelper.formatGpsLineHi(gpsFix))
                add(GpsLandHelper.formatDmsLineHi(gpsFix))
            } else {
                add("GPS: उपलब्ध नहीं")
            }
            if (address.isNotBlank()) add("पता: ${address.take(88)}")
            add("दिनांक/समय: $nowText")
        }

        val cardHeight = pad * 2f + titleSize * 1.35f + lines.size * lineGap
        val cardTop = (wrk.height - cardHeight - pad).coerceAtLeast(pad)
        val rect = RectF(pad, cardTop, wrk.width - pad, wrk.height - pad)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(190, 12, 16, 22)
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(110, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(rect, 18f, 18f, bgPaint)
        canvas.drawRoundRect(rect, 18f, 18f, borderPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(111, 227, 155)
            textSize = titleSize
            typeface = PdfTypefaces.bold(context)
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = bodySize
            typeface = PdfTypefaces.regular(context)
        }

        var y = cardTop + pad + titleSize
        canvas.drawText("UP Info Hub • GPS भूमि रिकॉर्ड", pad * 1.6f, y, titlePaint)
        y += lineGap * 1.05f
        val maxTextW = (wrk.width - pad * 3.2f).coerceAtLeast(100f)
        val measurePaint = android.text.TextPaint(textPaint)
        for (line in lines) {
            val fit = android.text.TextUtils.ellipsize(
                line, measurePaint, maxTextW, android.text.TextUtils.TruncateAt.END
            ).toString()
            canvas.drawText(fit, pad * 1.6f, y, textPaint)
            y += lineGap
        }

        val dir = gpsPhotosDir(context)
        val stampDate = Date(gpsFix?.timeMs?.takeIf { it > 0L } ?: System.currentTimeMillis())
        val outName = "GPS_${SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())}.jpg"
        val outFile = File(dir, outName)
        val tmpFile = File(dir, "$outName.tmp")
        FileOutputStream(tmpFile).use { out ->
            wrk.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        if (!tmpFile.renameTo(outFile)) {
            tmpFile.copyTo(outFile, overwrite = true)
            tmpFile.delete()
        }

        // Write EXIF GPS metadata tags
        runCatching {
            val exifOut = ExifInterface(outFile.absolutePath)
            val exifTime = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(stampDate)
            exifOut.setAttribute(ExifInterface.TAG_DATETIME, exifTime)
            exifOut.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, exifTime)
            if (gpsFix != null && GpsLandHelper.isValidCoordinate(gpsFix.latitude, gpsFix.longitude)) {
                exifOut.setAttribute(ExifInterface.TAG_GPS_LATITUDE, GpsLandHelper.toExifRational(gpsFix.latitude))
                exifOut.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, if (gpsFix.latitude >= 0) "N" else "S")
                exifOut.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, GpsLandHelper.toExifRational(gpsFix.longitude))
                exifOut.setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, if (gpsFix.longitude >= 0) "E" else "W")
            }
            exifOut.saveAttributes()
        }
        outFile
    } catch (e: CancellationException) {
        throw e
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: Exception) {
        null
    } finally {
        working?.let { if (!it.isRecycled) it.recycle() }
        scaled?.let { if (!it.isRecycled) it.recycle() }
        rotated?.let { if (!it.isRecycled) it.recycle() }
        raw?.let { if (!it.isRecycled) it.recycle() }
    }
}

private fun rotateBitmap(bmp: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        else -> return bmp
    }
    return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
}
