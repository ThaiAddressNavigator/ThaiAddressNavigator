package com.thaiaddress.navigator

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import coil.compose.AsyncImage
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.thaiaddress.navigator.data.AddressEntity
import com.thaiaddress.navigator.data.CoordinateHistoryEntity
import com.thaiaddress.navigator.data.CoordinateStatus
import com.thaiaddress.navigator.ui.MainViewModel
import com.thaiaddress.navigator.ui.SortOption
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels {
        val app = application as ThaiAddressApp
        MainViewModel.factory(app.repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                AppRoot(vm)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(vm: MainViewModel) {
    val nav = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val message by vm.message.collectAsState()

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearMessage()
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Thai Address Navigator (พัทลุง)") }) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = "list",
            modifier = Modifier.padding(padding)
        ) {
            composable("list") {
                AddressListScreen(
                    vm = vm,
                    onOpen = { id -> nav.navigate("detail/$id") },
                    onAdd = { nav.navigate("add") }
                )
            }
            composable(
                "detail/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { backStack ->
                val id = backStack.arguments?.getLong("id") ?: 0L
                AddressDetailScreen(
                    vm = vm,
                    addressId = id,
                    onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate("edit/$id") }
                )
            }
            composable(
                "edit/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { backStack ->
                val id = backStack.arguments?.getLong("id") ?: 0L
                AddressFormScreen(
                    vm = vm,
                    addressId = id,
                    onBack = { nav.popBackStack() }
                )
            }
            composable("add") {
                AddressFormScreen(
                    vm = vm,
                    addressId = null,
                    onBack = { nav.popBackStack() }
                )
            }
        }
    }
}

@Composable
fun AddressListScreen(vm: MainViewModel, onOpen: (Long) -> Unit, onAdd: () -> Unit) {
    val context = LocalContext.current
    val filters by vm.filters.collectAsState()
    val results by vm.results.collectAsState()
    val provinces by vm.provinces.collectAsState()
    val districts by vm.districts.collectAsState()
    val subdistricts by vm.subdistricts.collectAsState()
    val importResult by vm.importResult.collectAsState()

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) { /* best effort */ }
            vm.importFile(context, uri)
        }
    }

    val templateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    context.assets.open("address_template.csv").use { it.copyTo(out) }
                } ?: error("openOutputStream returned null")
            }.isSuccess
            vm.showMessage(if (saved) "บันทึกเทมเพลต CSV แล้ว" else "บันทึกเทมเพลต CSV ไม่สำเร็จ")
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text("ค้นหาที่อยู่ (ข้อมูลทดสอบจังหวัดพัทลุง)", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = filters.query,
            onValueChange = { v -> vm.updateFilters { it.copy(query = v) } },
            label = { Text("บ้านเลขที่ / หมู่บ้าน / ถนน") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        FilterDropdown(
            label = "จังหวัด",
            value = filters.province,
            options = provinces,
            onValueChange = { v -> vm.updateFilters { it.copy(province = v) } },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterDropdown(
                label = "อำเภอ",
                value = filters.district,
                options = districts,
                onValueChange = { v -> vm.updateFilters { it.copy(district = v) } },
                modifier = Modifier.weight(1f)
            )
            FilterDropdown(
                label = "ตำบล",
                value = filters.subdistrict,
                options = subdistricts,
                onValueChange = { v -> vm.updateFilters { it.copy(subdistrict = v) } },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("เรียงตาม:", style = MaterialTheme.typography.bodySmall)
            SortOption.values().forEach { option ->
                FilterChip(
                    selected = filters.sort == option,
                    onClick = { vm.updateFilters { it.copy(sort = option) } },
                    label = { Text(option.label) }
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = {
                importLauncher.launch(arrayOf(
                    "text/*",
                    "text/csv",
                    "application/vnd.ms-excel",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "application/octet-stream"
                ))
            }) { Text("นำเข้า CSV / Excel") }
            OutlinedButton(onClick = { onAdd() }) { Text("เพิ่มที่อยู่") }
            TextButton(onClick = { templateLauncher.launch("address_template.csv") }) {
                Text("ดาวน์โหลดเทมเพลต CSV")
            }
        }

        importResult?.let { r ->
            Spacer(Modifier.height(8.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(10.dp)) {
                    Text("ผลการนำเข้า: เพิ่ม ${r.imported.size} / ข้าม ${r.skipped}", fontWeight = FontWeight.Medium)
                    if (r.errors.isNotEmpty()) {
                        Text("ข้อผิดพลาด (แสดงสูงสุด 5):")
                        r.errors.take(5).forEach { Text("- $it", style = MaterialTheme.typography.bodySmall) }
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(onClick = { vm.clearImportResult() }) { Text("ปิด") }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "พบ ${results.size} รายการ",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { vm.resetFilters() }) { Text("ล้างตัวกรอง") }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (results.isEmpty()) {
                item {
                    Text(
                        "ไม่พบรายการ ลองล้างตัวกรองหรือค้นหาคำอื่น",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }
            }
            items(results, key = { it.id }) { item ->
                AddressRow(item = item, onClick = { onOpen(item.id) })
                HorizontalDivider()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterDropdown(
    label: String,
    value: String,
    options: List<String>,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {
                onValueChange(it)
                expanded = true
            },
            label = { Text(label) },
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = { expanded = !expanded }) {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            if (options.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("ไม่พบตัวเลือก — พิมพ์ต่อได้") },
                    onClick = { expanded = false }
                )
            } else {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            onValueChange(option)
                            expanded = false
                        }
                    )
                }
            }
            if (value.isNotBlank()) {
                DropdownMenuItem(
                    text = { Text("ล้าง$label") },
                    onClick = {
                        onValueChange("")
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun AddressRow(item: AddressEntity, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)
    ) {
        Text("${item.houseNumber} ${item.village?.let { "($it)" } ?: ""}", fontWeight = FontWeight.SemiBold)
        Text("ต.${item.subdistrict} อ.${item.district} จ.${item.province}", style = MaterialTheme.typography.bodyMedium)
        Text(statusLabel(item.coordinateStatus), style = MaterialTheme.typography.bodySmall, color = statusColor(item.coordinateStatus))
    }
}

@Composable
fun AddressDetailScreen(vm: MainViewModel, addressId: Long, onBack: () -> Unit, onEdit: () -> Unit) {
    val context = LocalContext.current
    val address by vm.observeAddress(addressId).collectAsState(initial = null)
    val history by vm.observeHistory(addressId).collectAsState(initial = emptyList())

    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingPhotoUri
        if (success && uri != null) {
            vm.savePhoto(addressId, uri.toString())
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createImageUri(context)
            pendingPhotoUri = uri
            takePictureLauncher.launch(uri)
        } else {
            vm.showMessage("ไม่ได้รับสิทธิ์กล้อง จึงไม่สามารถถ่ายภาพได้")
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            captureLocation(
                context = context,
                onResult = { lat, lng, acc ->
                    vm.saveFieldCoordinate(addressId, lat, lng, acc, "บันทึกจากการลงพื้นที่")
                },
                onError = { msg -> vm.showMessage(msg) }
            )
        } else {
            vm.showMessage("ไม่ได้รับสิทธิ์เข้าถึงตำแหน่ง จึงไม่สามารถบันทึกพิกัดได้")
        }
    }

    val a = address
    if (a == null) {
        Column(Modifier.padding(16.dp)) { Text("ไม่พบข้อมูล"); OutlinedButton(onClick = onBack) { Text("กลับ") } }
        return
    }

    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onBack) { Text("< กลับ") }
                OutlinedButton(onClick = onEdit) { Text("แก้ไข") }
            }
            Spacer(Modifier.height(8.dp))
            Text("บ้านเลขที่ ${a.houseNumber}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("${a.village.orEmpty()} ${a.road?.let { "ถ.$it" } ?: ""}".trim())
            Text("ต.${a.subdistrict} อ.${a.district} จ.${a.province} ${a.postalCode.orEmpty()}")
            Spacer(Modifier.height(4.dp))
            Text(statusLabel(a.coordinateStatus), color = statusColor(a.coordinateStatus), fontWeight = FontWeight.SemiBold)
            Text(
                "นโยบาย: ห้ามใช้พิกัดกลางหมู่บ้านแทนพิกัดบ้านรายหลัง และห้ามอ้างว่าเป็นตำแหน่งบ้านจริงหากยังไม่ยืนยันภาคสนาม",
                style = MaterialTheme.typography.bodySmall
            )
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("พิกัด", fontWeight = FontWeight.SemiBold)
                    Text("ละติจูด: ${a.latitude?.toString() ?: "-"}")
                    Text("ลองจิจูด: ${a.longitude?.toString() ?: "-"}")
                    Text("ความแม่นยำ (m): ${a.coordinateAccuracyM?.toString() ?: "-"}")
                    Text("แหล่งที่มา: ${a.coordinateSource ?: "-"}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            if (!openInMaps(context, a)) vm.showMessage("ไม่พบแอปสำหรับเปิดแผนที่")
                        }, enabled = a.latitude != null && a.longitude != null) {
                            Text("เปิด Google Maps")
                        }
                        OutlinedButton(onClick = {
                            if (!navigateInMaps(context, a)) vm.showMessage("ไม่พบแอปสำหรับนำทาง")
                        }, enabled = a.latitude != null && a.longitude != null) {
                            Text("นำทาง")
                        }
                    }
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ลงพื้นที่ / บันทึกพิกัด", fontWeight = FontWeight.SemiBold)
                    Text("บันทึกจาก GPS ของเครื่องเพื่อยืนยันตำแหน่งบ้าน (เก็บความแม่นยำและเวลา)", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = {
                        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (fine || coarse) {
                            captureLocation(
                                context = context,
                                onResult = { lat, lng, acc ->
                                    vm.saveFieldCoordinate(addressId, lat, lng, acc, "บันทึกจากการลงพื้นที่")
                                },
                                onError = { msg -> vm.showMessage(msg) }
                            )
                        } else {
                            locationPermissionLauncher.launch(
                                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                            )
                        }
                    }) { Text("บันทึกพิกัดจากตำแหน่งปัจจุบัน (FIELD_VERIFIED)") }

                    OutlinedButton(onClick = { vm.clearCoordinate(addressId, "ล้างพิกัดโดยผู้ใช้") }) {
                        Text("ล้างพิกัด")
                    }
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("รูปหน้าบ้าน", fontWeight = FontWeight.SemiBold)
                    if (!a.photoUri.isNullOrBlank()) {
                        AsyncImage(
                            model = Uri.parse(a.photoUri),
                            contentDescription = "House photo",
                            modifier = Modifier.fillMaxWidth().height(220.dp)
                        )
                    } else {
                        Text("ยังไม่มีรูป", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(onClick = {
                        val camGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (camGranted) {
                            val uri = createImageUri(context)
                            pendingPhotoUri = uri
                            takePictureLauncher.launch(uri)
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    }) { Text("ถ่ายภาพหน้าบ้าน") }
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ประวัติการแก้ไขพิกัด", fontWeight = FontWeight.SemiBold)
                    if (history.isEmpty()) {
                        Text("ยังไม่มีประวัติ", style = MaterialTheme.typography.bodySmall)
                    } else {
                        history.take(20).forEach { h -> HistoryRow(h) }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { showDeleteConfirm = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) { Text("ลบรายการนี้") }
        }

        item {
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("ลบรายการนี้?") },
            text = {
                Text("ลบบ้านเลขที่ ${a.houseNumber} ต.${a.subdistrict} อ.${a.district} ออกจากเครื่องถาวร รวมถึงประวัติพิกัดของรายการนี้")
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    vm.deleteAddress(addressId) { onBack() }
                }) { Text("ลบ", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("ยกเลิก") }
            }
        )
    }
}

@Composable
fun HistoryRow(h: CoordinateHistoryEntity) {
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(fmt.format(Date(h.changedAt)), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
        Text("จาก ${h.oldStatus ?: "-"} (${fmtCoord(h.oldLatitude, h.oldLongitude)}) -> ${h.newStatus} (${fmtCoord(h.newLatitude, h.newLongitude)})",
            style = MaterialTheme.typography.bodySmall)
        Text("ความแม่นยำ: ${h.accuracyM?.let { "%.1f m".format(it) } ?: "-"} | แหล่งที่มา: ${h.source ?: "-"}", style = MaterialTheme.typography.bodySmall)
        if (!h.note.isNullOrBlank()) Text("หมายเหตุ: ${h.note}", style = MaterialTheme.typography.bodySmall)
    }
}

private fun fmtCoord(lat: Double?, lng: Double?): String {
    return if (lat == null || lng == null) "-" else "%.6f, %.6f".format(lat, lng)
}

private fun statusLabel(status: CoordinateStatus): String = when (status) {
    CoordinateStatus.NO_COORDINATE -> "สถานะพิกัด: NO_COORDINATE (ยังไม่มีพิกัด)"
    CoordinateStatus.APPROXIMATE -> "สถานะพิกัด: APPROXIMATE (โดยประมาณ/ยังไม่ยืนยันบ้านรายหลัง)"
    CoordinateStatus.FIELD_VERIFIED -> "สถานะพิกัด: FIELD_VERIFIED (ยืนยันภาคสนาม)"
}

@Composable
private fun statusColor(status: CoordinateStatus) = when (status) {
    CoordinateStatus.NO_COORDINATE -> MaterialTheme.colorScheme.error
    CoordinateStatus.APPROXIMATE -> MaterialTheme.colorScheme.tertiary
    CoordinateStatus.FIELD_VERIFIED -> MaterialTheme.colorScheme.primary
}

private fun openInMaps(context: Context, a: AddressEntity): Boolean {
    val lat = a.latitude ?: return false
    val lng = a.longitude ?: return false
    val label = Uri.encode("บ้านเลขที่ ${a.houseNumber} ${a.subdistrict} ${a.district}")
    val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($label)")
    val intent = Intent(Intent.ACTION_VIEW, uri)
    return try {
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}

private fun navigateInMaps(context: Context, a: AddressEntity): Boolean {
    val lat = a.latitude ?: return false
    val lng = a.longitude ?: return false
    val uri = Uri.parse("google.navigation:q=$lat,$lng&mode=d")
    val intent = Intent(Intent.ACTION_VIEW, uri).apply { setPackage("com.google.android.apps.maps") }
    val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng"))
    return try {
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        try {
            context.startActivity(fallback)
            true
        } catch (_: Exception) {
            false
        }
    }
}

private fun createImageUri(context: Context): Uri {
    val dir = File(context.filesDir, "photos").apply { mkdirs() }
    val file = File(dir, "house_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}


private data class AddressFormValues(
    val houseNumber: String,
    val moo: String,
    val village: String,
    val road: String,
    val subdistrict: String,
    val district: String,
    val province: String,
    val postalCode: String,
    val notes: String
)

@Composable
fun AddressFormScreen(vm: MainViewModel, addressId: Long?, onBack: () -> Unit) {
    if (addressId == null) {
        AddressForm(
            initial = null,
            onBack = onBack,
            onSave = { f ->
                vm.addAddress(
                    f.houseNumber, f.moo, f.village, f.road, f.subdistrict,
                    f.district, f.province, f.postalCode, f.notes, onSuccess = onBack
                )
            }
        )
        return
    }

    val address by vm.observeAddress(addressId).collectAsState(initial = null)
    val a = address
    if (a == null) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onBack) { Text("< กลับ") }
            Text("กำลังโหลด หรือไม่พบรายการ")
        }
        return
    }
    AddressForm(
        initial = a,
        onBack = onBack,
        onSave = { f ->
            vm.updateAddress(
                a.id, f.houseNumber, f.moo, f.village, f.road, f.subdistrict,
                f.district, f.province, f.postalCode, f.notes, onSuccess = onBack
            )
        }
    )
}

@Composable
private fun AddressForm(
    initial: AddressEntity?,
    onBack: () -> Unit,
    onSave: (AddressFormValues) -> Unit
) {
    val isEdit = initial != null
    var houseNumber by remember(initial?.id) { mutableStateOf(initial?.houseNumber.orEmpty()) }
    var moo by remember(initial?.id) { mutableStateOf(initial?.moo.orEmpty()) }
    var village by remember(initial?.id) { mutableStateOf(initial?.village.orEmpty()) }
    var road by remember(initial?.id) { mutableStateOf(initial?.road.orEmpty()) }
    var subdistrict by remember(initial?.id) { mutableStateOf(initial?.subdistrict.orEmpty()) }
    var district by remember(initial?.id) { mutableStateOf(initial?.district.orEmpty()) }
    var province by remember(initial?.id) { mutableStateOf(initial?.province ?: "พัทลุง") }
    var postalCode by remember(initial?.id) { mutableStateOf(initial?.postalCode.orEmpty()) }
    var notes by remember(initial?.id) { mutableStateOf(initial?.notes.orEmpty()) }

    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            OutlinedButton(onClick = onBack) { Text("< กลับ") }
            Spacer(Modifier.height(8.dp))
            Text(
                if (isEdit) "แก้ไขที่อยู่" else "เพิ่มที่อยู่ (ข้อมูลทดสอบ/ภาคสนาม)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text("ห้ามกรอกข้อมูลทะเบียนบ้านจริงโดยไม่มีสิทธิ์", style = MaterialTheme.typography.bodySmall)
        }
        item { OutlinedTextField(houseNumber, { houseNumber = it }, label = { Text("บ้านเลขที่ *") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(moo, { moo = it }, label = { Text("หมู่") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(village, { village = it }, label = { Text("หมู่บ้าน/ชุมชน") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(road, { road = it }, label = { Text("ถนน") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(subdistrict, { subdistrict = it }, label = { Text("ตำบล *") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(district, { district = it }, label = { Text("อำเภอ *") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(province, { province = it }, label = { Text("จังหวัด *") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(postalCode, { postalCode = it }, label = { Text("รหัสไปรษณีย์") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(notes, { notes = it }, label = { Text("หมายเหตุ") }, modifier = Modifier.fillMaxWidth()) }
        item {
            Button(onClick = {
                onSave(
                    AddressFormValues(
                        houseNumber = houseNumber,
                        moo = moo,
                        village = village,
                        road = road,
                        subdistrict = subdistrict,
                        district = district,
                        province = province,
                        postalCode = postalCode,
                        notes = notes
                    )
                )
            }, modifier = Modifier.fillMaxWidth()) {
                Text(if (isEdit) "บันทึกการแก้ไข" else "บันทึกรายการ")
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
private fun captureLocation(
    context: Context,
    onResult: (Double, Double, Float?) -> Unit,
    onError: (String) -> Unit = {}
) {
    val client = LocationServices.getFusedLocationProviderClient(context)
    val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarseGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (!fineGranted && !coarseGranted) {
        onError("ยังไม่ได้รับสิทธิ์เข้าถึงตำแหน่ง")
        return
    }

    val cts = CancellationTokenSource()
    client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
        .addOnSuccessListener { loc ->
            if (loc != null) {
                onResult(loc.latitude, loc.longitude, if (loc.hasAccuracy()) loc.accuracy else null)
            } else {
                // fallback to lastLocation
                client.lastLocation
                    .addOnSuccessListener { last ->
                        if (last != null) {
                            onResult(last.latitude, last.longitude, if (last.hasAccuracy()) last.accuracy else null)
                        } else {
                            onError("ไม่พบตำแหน่งปัจจุบัน กรุณาลองอีกครั้ง")
                        }
                    }
                    .addOnFailureListener {
                        onError("ไม่สามารถอ่านตำแหน่งล่าสุดได้")
                    }
            }
        }
        .addOnFailureListener {
            client.lastLocation
                .addOnSuccessListener { last ->
                    if (last != null) {
                        onResult(last.latitude, last.longitude, if (last.hasAccuracy()) last.accuracy else null)
                    } else {
                        onError("ไม่สามารถระบุตำแหน่งได้ กรุณาเปิด GPS แล้วลองใหม่")
                    }
                }
                .addOnFailureListener {
                    onError("ไม่สามารถระบุตำแหน่งได้ กรุณาเปิด GPS แล้วลองใหม่")
                }
        }
}
