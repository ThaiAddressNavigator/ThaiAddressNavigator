package com.thaiaddress.navigator.importer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.thaiaddress.navigator.data.AddressEntity
import com.thaiaddress.navigator.data.CoordinateStatus
import org.apache.poi.ss.usermodel.WorkbookFactory
import java.io.BufferedReader
import java.io.InputStreamReader

data class ImportResult(
    val imported: List<AddressEntity>,
    val skipped: Int,
    val errors: List<String>
)

/**
 * Imports address rows from CSV or Excel (.xlsx/.xls).
 *
 * Expected columns (header names, case-insensitive, Thai/English accepted):
 * houseNumber|บ้านเลขที่, moo|หมู่, village|หมู่บ้าน, road|ถนน,
 * subdistrict|ตำบล, district|อำเภอ, province|จังหวัด, postalCode|รหัสไปรษณีย์,
 * latitude|lat|ละติจูด, longitude|lng|ลองจิจูด, status|สถานะพิกัด, notes|หมายเหตุ
 *
 * Policy: imported coordinates are NEVER assumed to be exact house locations unless
 * explicitly marked FIELD_VERIFIED. If lat/lng provided without verified status,
 * we mark as APPROXIMATE and label source as IMPORTED_APPROX.
 */
object AddressImporter {

    fun import(context: Context, uri: Uri): ImportResult {
        val name = displayName(context, uri).lowercase()
        return when {
            name.endsWith(".csv") -> importCsv(context, uri)
            name.endsWith(".xlsx") || name.endsWith(".xls") -> importExcel(context, uri)
            // SAF document URIs often hide the file extension, so sniff the content too.
            looksLikeExcel(context, uri) -> importExcel(context, uri)
            else -> importCsv(context, uri)
        }
    }

    private fun displayName(context: Context, uri: Uri): String {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) cursor.getString(index) else null
                } else null
            }
        }.getOrNull() ?: uri.lastPathSegment.orEmpty()
    }

    /** XLSX is a ZIP archive; legacy XLS is an OLE2 compound file. */
    private fun looksLikeExcel(context: Context, uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val head = ByteArray(4)
                if (input.read(head) < 4) return@use false
                val zip = head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()
                val ole = head[0] == 0xD0.toByte() && head[1] == 0xCF.toByte() &&
                        head[2] == 0x11.toByte() && head[3] == 0xE0.toByte()
                zip || ole
            } ?: false
        }.getOrDefault(false)
    }

    private fun importCsv(context: Context, uri: Uri): ImportResult {
        context.contentResolver.openInputStream(uri).use { input ->
            if (input == null) return ImportResult(emptyList(), 0, listOf("Cannot open file"))
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
                return importCsvLines(reader.readLines())
            }
        }
    }

    /**
     * Pure CSV parsing entry point, kept separate from Android I/O so it can be unit tested.
     * First non-blank line is the header; following lines are data rows.
     */
    internal fun importCsvLines(rawLines: List<String>): ImportResult {
        val lines = rawLines.filter { it.isNotBlank() }
        if (lines.isEmpty()) return ImportResult(emptyList(), 0, listOf("CSV is empty"))
        val header = parseCsvLine(lines.first()).map { normalizeHeader(it) }
        val idx = headerIndex(header)
        val imported = mutableListOf<AddressEntity>()
        val errors = mutableListOf<String>()
        var skipped = 0
        for ((i, line) in lines.drop(1).withIndex()) {
            val rowNum = i + 2
            val cols = parseCsvLine(line)
            val row = idxFromCols(idx, cols)
            val entity = rowToEntity(row)
            when {
                entity == null -> skipped++
                entity.province.isBlank() || entity.district.isBlank() || entity.subdistrict.isBlank() || entity.houseNumber.isBlank() -> {
                    skipped++; errors += "Row $rowNum: missing required fields"
                }
                else -> imported += entity
            }
        }
        return ImportResult(imported, skipped, errors)
    }

    private fun importExcel(context: Context, uri: Uri): ImportResult {
        context.contentResolver.openInputStream(uri).use { input ->
            if (input == null) return ImportResult(emptyList(), 0, listOf("Cannot open file"))
            WorkbookFactory.create(input).use { wb ->
                val sheet = wb.getSheetAt(0) ?: return ImportResult(emptyList(), 0, listOf("No sheet"))
                val headerRow = sheet.getRow(0) ?: return ImportResult(emptyList(), 0, listOf("Missing header row"))
                val header = (0 until headerRow.lastCellNum.toInt()).map { c ->
                    normalizeHeader(headerRow.getCell(c)?.toString().orEmpty())
                }
                val idx = headerIndex(header)
                val imported = mutableListOf<AddressEntity>()
                val errors = mutableListOf<String>()
                var skipped = 0
                for (r in 1..sheet.lastRowNum) {
                    val rowObj = sheet.getRow(r) ?: continue
                    val cols = (0 until header.size.coerceAtLeast(rowObj.lastCellNum.toInt())).map { c ->
                        rowObj.getCell(c)?.toString()?.trim().orEmpty()
                    }
                    if (cols.all { it.isBlank() }) continue
                    val row = idxFromCols(idx, cols)
                    val entity = rowToEntity(row)
                    when {
                        entity == null -> skipped++
                        entity.province.isBlank() || entity.district.isBlank() || entity.subdistrict.isBlank() || entity.houseNumber.isBlank() -> {
                            skipped++; errors += "Row ${r + 1}: missing required fields"
                        }
                        else -> imported += entity
                    }
                }
                return ImportResult(imported, skipped, errors)
            }
        }
    }

    private data class RowMap(
        val houseNumber: String = "",
        val moo: String = "",
        val village: String = "",
        val road: String = "",
        val subdistrict: String = "",
        val district: String = "",
        val province: String = "",
        val postalCode: String = "",
        val lat: String = "",
        val lng: String = "",
        val status: String = "",
        val notes: String = ""
    )

    private fun headerIndex(header: List<String>): Map<String, Int> {
        fun find(vararg keys: String): Int = header.indexOfFirst { h -> keys.any { k -> h == k } }
        return mapOf(
            "houseNumber" to find("housenumber", "house_no", "house", "บ้านเลขที่", "เลขที่บ้าน"),
            "moo" to find("moo", "หมู่", "หมู่ที่"),
            "village" to find("village", "หมู่บ้าน", "ชุมชน"),
            "road" to find("road", "ถนน"),
            "subdistrict" to find("subdistrict", "tambon", "ตำบล", "แขวง"),
            "district" to find("district", "amphoe", "อำเภอ", "เขต"),
            "province" to find("province", "จังหวัด"),
            "postalCode" to find("postalcode", "postcode", "zip", "รหัสไปรษณีย์"),
            "lat" to find("latitude", "lat", "ละติจูด"),
            "lng" to find("longitude", "lng", "lon", "ลองจิจูด"),
            "status" to find("status", "coordinate_status", "สถานะพิกัด"),
            "notes" to find("notes", "note", "หมายเหตุ")
        )
    }

    private fun idxFromCols(idx: Map<String, Int>, cols: List<String>): RowMap {
        fun g(key: String) = idx[key]?.takeIf { it >= 0 }?.let { cols.getOrNull(it)?.trim().orEmpty() }.orEmpty()
        return RowMap(
            houseNumber = g("houseNumber"),
            moo = g("moo"),
            village = g("village"),
            road = g("road"),
            subdistrict = g("subdistrict"),
            district = g("district"),
            province = g("province"),
            postalCode = g("postalCode"),
            lat = g("lat"),
            lng = g("lng"),
            status = g("status"),
            notes = g("notes")
        )
    }

    private fun rowToEntity(r: RowMap): AddressEntity? {
        if (r.houseNumber.isBlank() && r.subdistrict.isBlank() && r.district.isBlank() && r.province.isBlank()) return null
        val lat = r.lat.toDoubleOrNull()
        val lng = r.lng.toDoubleOrNull()
        val hasValidCoords = lat != null && lng != null &&
                lat in -90.0..90.0 && lng in -180.0..180.0
        val explicitStatus = parseStatus(r.status)
        val (status, source) = when {
            !hasValidCoords || explicitStatus == CoordinateStatus.NO_COORDINATE ->
                CoordinateStatus.NO_COORDINATE to null
            explicitStatus == CoordinateStatus.FIELD_VERIFIED ->
                CoordinateStatus.FIELD_VERIFIED to "IMPORTED_VERIFIED"
            // Never claim imported/derived point as exact house location by default.
            else -> CoordinateStatus.APPROXIMATE to "IMPORTED_APPROX"
        }
        val safeLat = if (status == CoordinateStatus.NO_COORDINATE) null else lat
        val safeLng = if (status == CoordinateStatus.NO_COORDINATE) null else lng
        return AddressEntity(
            houseNumber = r.houseNumber,
            moo = r.moo.ifBlank { null },
            village = r.village.ifBlank { null },
            road = r.road.ifBlank { null },
            subdistrict = r.subdistrict,
            district = r.district,
            province = r.province,
            postalCode = r.postalCode.ifBlank { null },
            latitude = safeLat,
            longitude = safeLng,
            coordinateStatus = status,
            coordinateSource = source,
            notes = r.notes.ifBlank { null }
        )
    }

    private fun parseStatus(raw: String): CoordinateStatus? {
        return when (raw.trim().uppercase()) {
            "FIELD_VERIFIED", "VERIFIED", "ยืนยันแล้ว", "ยืนยันภาคสนาม" -> CoordinateStatus.FIELD_VERIFIED
            "APPROXIMATE", "APPROX", "โดยประมาณ" -> CoordinateStatus.APPROXIMATE
            "NO_COORDINATE", "NONE", "ไม่มีพิกัด" -> CoordinateStatus.NO_COORDINATE
            else -> null
        }
    }

    private fun normalizeHeader(h: String): String =
        h.trim().lowercase().replace(" ", "_").replace("\uFEFF", "")

    // Minimal CSV parser (handles quoted commas)
    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"'); i++
                    } else inQuotes = !inQuotes
                }
                c == ',' && !inQuotes -> { out += sb.toString(); sb.clear() }
                else -> sb.append(c)
            }
            i++
        }
        out += sb.toString()
        return out
    }
}
