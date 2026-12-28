package com.upbhulekh.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.location.Geocoder
import android.location.Location
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.upbhulekh.app.data.GpsLandHelper
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

/**
 * HYBRID GPS Land Camera — stamps translucent Hindi land/GPS card onto a photo
 * captured via the system camera app (`ActivityResultContracts.TakePicture`).
 *
 * Uses zero `CAMERA` permission (only `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`).
 */
@Composable
fun GpsLandCameraScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var village by rememberSaveable { mutableStateOf("") }
    var khata by rememberSaveable { mutableStateOf("") }
    var gata by rememberSaveable { mutableStateOf("") }
    var area by rememberSaveable { mutableStateOf("") }
    var owner by rememberSaveable { mutableStateOf("") }

    var locationState by remember { mutableStateOf<Location?>(null) }
    var addressText by remember { mutableStateOf<String?>(null) }
    var fetchingLoc by remember { mutableStateOf(false) }
    var processingPhoto by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var pendingPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var savedPhotos by remember { mutableStateOf(listGpsPhotos(context)) }
    var previewFile by remember { mutableStateOf<File?>(null) }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun refreshLocation() {
        if (!hasLocationPermission()) return
        scope.launch {
            fetchingLoc = true
            statusMsg = "GPS लोकेशन प्राप्त हो रही है..."
            val loc = fetchBestLocation(context)
            locationState = loc
            if (loc != null) {
                addressText = reverseGeocode(context, loc.latitude, loc.longitude)
                statusMsg = "लोकेशन प्राप्त: ${GpsLandHelper.accuracyLabelHi(loc.accuracy)}"
            } else {
                statusMsg = "लोकेशन नहीं मिली — कृपया GPS चालू करें और खुले स्थान पर प्रयास करें।"
            }
            fetchingLoc = false
        }
    }

    val locPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok) {
            refreshLocation()
        } else {
            statusMsg = "GPS लोकेशन अनुमति आवश्यक है।"
            Toast.makeText(context, "कृपया लोकेशन अनुमति दें।", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val rawFile = pendingPhotoPath?.let { File(it) }
        pendingPhotoPath = null
        if (!success || rawFile == null || !rawFile.exists() || rawFile.length() == 0L) {
            runCatching { rawFile?.delete() }
            statusMsg = "फ़ोटो कैप्चर रद्द हुआ।"
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            processingPhoto = true
            statusMsg = "फ़ोटो पर GPS विवरण अंकित हो रहा है..."
            val outFile = withContext(Dispatchers.IO) {
                stampAndSavePhoto(
                    context = context,
                    sourceFile = rawFile,
                    village = village.trim(),
                    khata = khata.trim(),
                    gata = gata.trim(),
                    area = area.trim(),
                    owner = owner.trim(),
                    location = locationState,
                    address = addressText
                )
            }
            runCatching { rawFile.delete() }
            processingPhoto = false
            if (outFile != null) {
                savedPhotos = listGpsPhotos(context)
                previewFile = outFile
                statusMsg = "GPS लैंड फ़ोटो सुरक्षित सेव हो गई।"
                Toast.makeText(context, statusMsg, Toast.LENGTH_SHORT).show()
            } else {
                statusMsg = "फ़ोटो प्रोसेस नहीं हो सकी। कृपया फिर प्रयास करें।"
            }
        }
    }

    fun launchSystemCamera() {
        val tmpDir = File(context.filesDir, "tmp_camera").apply { mkdirs() }
        val tmpFile = File(tmpDir, "raw_${System.currentTimeMillis()}.jpg")
        val uri = try {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tmpFile)
        } catch (e: Exception) {
            statusMsg = "कैमरा शुरू नहीं हो सका: ${e.message}"
            return
        }
        pendingPhotoPath = tmpFile.absolutePath
        try {
            cameraLauncher.launch(uri)
        } catch (_: Exception) {
            pendingPhotoPath = null
            runCatching { tmpFile.delete() }
            statusMsg = "इस डिवाइस पर कैमरा ऐप उपलब्ध नहीं है।"
        }
    }

    LaunchedEffect(Unit) {
        if (hasLocationPermission()) {
            refreshLocation()
        }
    }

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
                                if (hasLocationPermission()) refreshLocation()
                                else locPermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        ) {
                            Text(if (hasLocationPermission()) "↻ GPS रिफ्रेश" else "GPS अनुमति दें")
                        }
                    }
                    val loc = locationState
                    if (loc != null) {
                        Text(
                            "निर्देशांक: ${GpsLandHelper.formatDecimal(loc.latitude, loc.longitude)}",
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "DMS: ${GpsLandHelper.toDms(loc.latitude, true)}  ${GpsLandHelper.toDms(loc.longitude, false)}",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val heading = if (loc.hasBearing()) GpsLandHelper.compassDirectionHi(loc.bearing) else "उपलब्ध नहीं"
                        Text(
                            "सटीकता: ${GpsLandHelper.accuracyLabelHi(loc.accuracy)} • दिशा: $heading",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        addressText?.takeIf { it.isNotBlank() }?.let {
                            Text("पता: $it", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        Text(
                            "अभी GPS लोकेशन लोड नहीं हुई है। (बिना लोकेशन भी फ़ोटो ले सकते हैं।)",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                        enabled = !processingPhoto,
                        onClick = { launchSystemCamera() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
                    ) {
                        Text("कैमरा खोलें व GPS फ़ोटो लें", fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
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
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { shareGpsPhoto(context, file) }) {
                                    Text("शेयर करें")
                                }
                                OutlinedButton(onClick = {
                                    if (file.delete()) {
                                        previewFile = null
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
                            TextButton(onClick = { previewFile = file }) { Text("देखें") }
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

@SuppressLint("MissingPermission")
private suspend fun fetchBestLocation(context: Context): Location? {
    val client = LocationServices.getFusedLocationProviderClient(context)
    val fresh = suspendCancellableCoroutine<Location?> { cont ->
        val cts = CancellationTokenSource()
        cont.invokeOnCancellation { cts.cancel() }
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
            .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
            .addOnFailureListener { if (cont.isActive) cont.resume(null) }
    }
    if (fresh != null) return fresh
    return suspendCancellableCoroutine { cont ->
        client.lastLocation
            .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
            .addOnFailureListener { if (cont.isActive) cont.resume(null) }
    }
}

@Suppress("DEPRECATION")
private suspend fun reverseGeocode(context: Context, lat: Double, lon: Double): String? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(context, Locale("hi", "IN"))
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<android.location.Address>) {
                        val line = addresses.firstOrNull()?.getAddressLine(0)
                        if (cont.isActive) cont.resume(line)
                    }
                    override fun onError(errorMessage: String?) {
                        if (cont.isActive) cont.resume(null)
                    }
                })
            }
        } else {
            withContext(Dispatchers.IO) {
                geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()?.getAddressLine(0)
            }
        }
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
    location: Location?,
    address: String?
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
            if (location != null) {
                add("GPS: ${GpsLandHelper.formatDecimal(location.latitude, location.longitude)}  (${GpsLandHelper.accuracyLabelHi(location.accuracy)})")
                val heading = if (location.hasBearing()) " • दिशा: ${GpsLandHelper.compassDirectionHi(location.bearing)}" else ""
                add("DMS: ${GpsLandHelper.toDms(location.latitude, true)} ${GpsLandHelper.toDms(location.longitude, false)}$heading")
            } else {
                add("GPS: उपलब्ध नहीं")
            }
            if (!address.isNullOrBlank()) add("पता: ${address.take(88)}")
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
        for (line in lines) {
            canvas.drawText(line, pad * 1.6f, y, textPaint)
            y += lineGap
        }

        val outName = "GPS_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.jpg"
        val outFile = File(gpsPhotosDir(context), outName)
        FileOutputStream(outFile).use { out ->
            wrk.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        wrk.recycle()
        working = null

        // Write EXIF GPS metadata tags
        runCatching {
            val exifOut = ExifInterface(outFile.absolutePath)
            exifOut.setAttribute(
                ExifInterface.TAG_DATETIME,
                SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(Date())
            )
            if (location != null) {
                exifOut.setAttribute(ExifInterface.TAG_GPS_LATITUDE, GpsLandHelper.toExifRational(location.latitude))
                exifOut.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, if (location.latitude >= 0) "N" else "S")
                exifOut.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, GpsLandHelper.toExifRational(location.longitude))
                exifOut.setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, if (location.longitude >= 0) "E" else "W")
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
