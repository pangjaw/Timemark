package com.sintelis.timemark.ui

import android.location.Address
import android.location.Location
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sintelis.timemark.domain.LocationState
import com.sintelis.timemark.domain.AccuracyUnit
import com.sintelis.timemark.domain.CoordinateFormat
import com.sintelis.timemark.domain.DateFormatStyle
import com.sintelis.timemark.domain.SavedAddress
import com.sintelis.timemark.domain.WatermarkAccent
import com.sintelis.timemark.domain.WatermarkConfig
import com.sintelis.timemark.domain.watermarkCoordinates
import com.sintelis.timemark.location.LocationController
import java.util.Locale

data class AddressDraft(
    val isManual: Boolean,
    val value: SavedAddress,
    val visible: Boolean,
    val favorites: List<SavedAddress>
) {
    fun applyTo(location: LocationState): LocationState {
        val address = when {
            isManual -> value
            location.isAddressManual -> SavedAddress("", "")
            else -> SavedAddress(location.addressLine1, location.addressLine2)
        }
        return location.copy(addressLine1 = address.line1, addressLine2 = address.line2, isAddressManual = isManual)
    }
}

private data class AddressMatch(val address: SavedAddress, val meters: Float?)

enum class TemplatePage(val title: String) {
    OVERVIEW("Edit Template"), ADDRESS("Alamat"), LOGO("Logo"), COORDINATES("Koordinat"), DATE("Waktu"), COLOR("Color")
}

data class TemplateDraft(
    val address: AddressDraft,
    val config: WatermarkConfig,
    val directDate: String? = null,
    val rowStartMinute: Int? = null
) {
    fun applyTo(location: LocationState): LocationState = address.applyTo(location)

    fun applyTo(current: WatermarkConfig): WatermarkConfig = current.copy(
        showAddress = address.visible,
        favoriteAddresses = address.favorites,
        showGpsPill = config.showGpsPill,
        showLogo = config.showLogo,
        logoFileName = config.logoFileName,
        showDate = config.showDate,
        coordinateFormat = config.coordinateFormat,
        accuracyUnit = config.accuracyUnit,
        dateFormatStyle = config.dateFormatStyle,
        accentColor = config.accentColor
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplateEditor(
    draft: TemplateDraft,
    page: TemplatePage,
    location: LocationState,
    deviceFix: Location?,
    locationAvailability: LocationAvailability = LocationAvailability.NORMAL,
    locationController: LocationController,
    refreshing: Boolean,
    onChange: (TemplateDraft) -> Unit,
    onNavigate: (TemplatePage) -> Unit,
    dateSummary: String,
    datePickerLabel: String,
    onPickDate: (() -> Unit)?,
    onPickLogo: () -> Unit,
    onResetLogo: () -> Unit,
    loadingLogo: Boolean,
    onShare: () -> Unit,
    onRefreshGps: () -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        BackHandler(enabled = page != TemplatePage.OVERVIEW) { onNavigate(TemplatePage.OVERVIEW) }
        val config = draft.config
        val changeConfig: (WatermarkConfig) -> Unit = { onChange(draft.copy(config = it)) }
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (page != TemplatePage.OVERVIEW) TextButton(onClick = { onNavigate(TemplatePage.OVERVIEW) }) { Text("Kembali") }
                Text(page.title, Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                if (page == TemplatePage.OVERVIEW) TextButton(onClick = onShare) { Text("Share") }
                TextButton(onClick = onDismiss) { Text("Batal") }
            }
            HorizontalDivider()
            if (page == TemplatePage.ADDRESS) {
                AddressEditor(draft.address, location, deviceFix, locationAvailability, locationController, refreshing, onRefreshGps) {
                    onChange(draft.copy(address = it))
                }
            } else Column(Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                when (page) {
                    TemplatePage.OVERVIEW -> {
                        TemplateRow(TemplatePage.ADDRESS, location.addressLine1.ifBlank { location.addressLine2 }.ifBlank { "Atur alamat" }, draft.address.visible, onNavigate) {
                            onChange(draft.copy(address = draft.address.copy(visible = it)))
                        }
                        TemplateRow(TemplatePage.LOGO, if (config.logoFileName == null) "KAI" else "Gambar dari HP", config.showLogo, onNavigate) { changeConfig(config.copy(showLogo = it)) }
                        TemplateRow(TemplatePage.COORDINATES, config.coordinateFormat.label, config.showGpsPill, onNavigate) { changeConfig(config.copy(showGpsPill = it)) }
                        TemplateRow(TemplatePage.DATE, dateSummary, config.showDate, onNavigate) { changeConfig(config.copy(showDate = it)) }
                    }
                    TemplatePage.LOGO -> {
                        TextButton(onClick = onPickLogo, enabled = !loadingLogo) { Text(if (loadingLogo) "Memuat gambar…" else "Pilih gambar dari HP") }
                        TextButton(onClick = onResetLogo, enabled = config.logoFileName != null && !loadingLogo) { Text("Gunakan logo KAI") }
                    }
                    TemplatePage.COORDINATES -> {
                        val sample = if (location.hasCoordinates) location else LocationState(-6.593787, 106.790467, hasGpsFix = true)
                        if (!location.hasCoordinates) Text("Contoh format", modifier = Modifier.padding(top = 12.dp))
                        CoordinateFormat.entries.forEach { format ->
                            TemplateOption("${format.label}: ${sample.watermarkCoordinates(format, AccuracyUnit.OFF)}", format == config.coordinateFormat) {
                                changeConfig(config.copy(coordinateFormat = format))
                            }
                        }
                        HorizontalDivider()
                        Text("Akurasi GPS", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                        AccuracyUnit.entries.forEach { unit ->
                            TemplateOption(unit.label, unit == config.accuracyUnit) { changeConfig(config.copy(accuracyUnit = unit)) }
                        }
                    }
                    TemplatePage.DATE -> {
                        Text(dateSummary, modifier = Modifier.padding(vertical = 12.dp))
                        if (onPickDate != null) TextButton(onClick = onPickDate) { Text(datePickerLabel) }
                        TemplateOption("Nov 12 2026", config.dateFormatStyle == DateFormatStyle.PILL_SHORT_MONTH) {
                            changeConfig(config.copy(dateFormatStyle = DateFormatStyle.PILL_SHORT_MONTH))
                        }
                        TemplateOption("12 Nov, 2026", config.dateFormatStyle == DateFormatStyle.DAY_COMMA_MONTH) {
                            changeConfig(config.copy(dateFormatStyle = DateFormatStyle.DAY_COMMA_MONTH))
                        }
                    }
                    TemplatePage.COLOR -> WatermarkAccent.entries.forEach { accent ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(20.dp).background(Color(accent.argb)))
                            TemplateOption(accent.label, accent == config.accentColor) { changeConfig(config.copy(accentColor = accent)) }
                        }
                    }
                    TemplatePage.ADDRESS -> Unit
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (page == TemplatePage.OVERVIEW) TextButton(onClick = { onNavigate(TemplatePage.COLOR) }) { Text("Color") }
                Button(onClick = onSave, enabled = !loadingLogo, modifier = Modifier.weight(1f)) { Text("Done") }
            }
        }
    }
}

@Composable
private fun TemplateRow(page: TemplatePage, summary: String, visible: Boolean, onNavigate: (TemplatePage) -> Unit, onToggle: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clickable { onNavigate(page) }.padding(vertical = 12.dp)) {
            Text(page.title, fontWeight = FontWeight.Bold)
            Text(summary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Switch(checked = visible, onCheckedChange = onToggle)
    }
    HorizontalDivider()
}

@Composable
private fun TemplateOption(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onSelect).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(horizontal = 12.dp))
        Text(label)
    }
}

@Composable
private fun AddressEditor(
    draft: AddressDraft,
    location: LocationState,
    deviceFix: Location?,
    locationAvailability: LocationAvailability,
    locationController: LocationController,
    refreshing: Boolean,
    onRefreshGps: () -> Unit,
    onChange: (AddressDraft) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var searchRequest by remember { mutableStateOf(0) }
    var searching by remember { mutableStateOf(false) }
    var matches by remember { mutableStateOf<List<AddressMatch>?>(null) }
    var nearby by remember { mutableStateOf<List<AddressMatch>?>(null) }
    val near = deviceFix?.takeIf { location.hasCoordinates }
    val currentOrigin by rememberUpdatedState(near)

    fun List<Address>.asMatches(origin: Location?): List<AddressMatch> = mapNotNull { result ->
        val (first, second) = locationController.formatTwoLineAddress(result)
        if (first.isBlank() && second.isBlank()) return@mapNotNull null
        val distance = if (origin != null && result.hasLatitude() && result.hasLongitude()) {
            val meter = FloatArray(1)
            Location.distanceBetween(origin.latitude, origin.longitude, result.latitude, result.longitude, meter)
            meter[0]
        } else null
        AddressMatch(SavedAddress(first, second), distance)
    }.distinctBy { it.address }.sortedBy { it.meters ?: Float.MAX_VALUE }

    LaunchedEffect(near != null, refreshing) {
        if (refreshing) return@LaunchedEffect
        val origin = currentOrigin
        nearby = origin?.let { locationController.nearbyAddresses(it).asMatches(it) }
    }

    LaunchedEffect(searchRequest, query) {
        if (!searching) return@LaunchedEffect
        val origin = currentOrigin
        matches = locationController.searchAddresses(query.trim(), origin).asMatches(origin)
        searching = false
    }

    Column(Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val accuracy = deviceFix?.takeIf { it.hasAccuracy() && location.hasGpsFix }?.accuracy
            val accuracyText = accuracy?.let { String.format(Locale.US, "±%.0f m", it) }
            val status = when (locationAvailability) {
                LocationAvailability.PERMISSION_DENIED -> "Izin lokasi ditolak"
                LocationAvailability.DISABLED -> "Lokasi perangkat mati"
                LocationAvailability.APPROXIMATE ->
                    listOfNotNull("Lokasi perkiraan", accuracyText).joinToString(" · ")
                LocationAvailability.NORMAL -> when {
                    !location.hasCoordinates && accuracy == null -> "Menunggu GPS"
                    accuracyText != null -> "GPS aktif · $accuracyText"
                    location.hasCoordinates -> "GPS aktif"
                    else -> "Akurasi GPS belum tersedia"
                }
            }
            Text(status, Modifier.weight(1f))
            TextButton(onClick = onRefreshGps, enabled = !refreshing) {
                Text(if (refreshing) "Memperbarui GPS…" else "Perbarui GPS")
            }
        }
        Row(Modifier.fillMaxWidth().clickable { onChange(draft.copy(isManual = false)) }, verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = !draft.isManual, onClick = null, modifier = Modifier.padding(12.dp))
            Text("Gunakan alamat otomatis")
        }
        Row(Modifier.fillMaxWidth().clickable {
            val value = if (draft.value.line1.isBlank() && draft.value.line2.isBlank()) SavedAddress(location.addressLine1, location.addressLine2) else draft.value
            onChange(draft.copy(isManual = true, value = value))
        }, verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = draft.isManual, onClick = null, modifier = Modifier.padding(12.dp))
            Text("Alamat pilihan / manual")
        }
        if (draft.isManual) {
            OutlinedTextField(draft.value.line1, { onChange(draft.copy(value = draft.value.copy(line1 = it.take(160)))) }, Modifier.fillMaxWidth(), label = { Text("Alamat baris 1") }, singleLine = true)
            OutlinedTextField(draft.value.line2, { onChange(draft.copy(value = draft.value.copy(line2 = it.take(160)))) }, Modifier.fillMaxWidth(), label = { Text("Alamat baris 2") }, singleLine = true)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(query, { query = it.take(160); matches = null; searching = false }, Modifier.weight(1f), label = { Text("Cari alamat") }, singleLine = true)
            TextButton(onClick = { searchRequest++; searching = true; matches = null }, enabled = query.isNotBlank() && !searching) { Text("Cari") }
        }
        if (searching) Text("Mencari alamat…")
        if (matches?.isEmpty() == true) Text("Alamat tidak ditemukan. Coba kata kunci lain atau isi manual.")
        if (draft.favorites.isNotEmpty() && matches == null && !searching) Text("Favorit", fontWeight = FontWeight.Bold)
        val showNearby = query.isBlank() && matches == null && !searching && near != null
        val favorites = if (matches == null && !searching) draft.favorites.map { AddressMatch(it, null) } else emptyList()
        val candidates = matches.orEmpty()
        val shownNearby = if (showNearby) nearby.orEmpty().filterNot { it.address in draft.favorites } else emptyList()
        (favorites + candidates + shownNearby).forEachIndexed { index, (address, meters) ->
            if (showNearby && shownNearby.isNotEmpty() && index == favorites.size) Text("Alamat sekitar", fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clickable { onChange(draft.copy(isManual = true, value = address)) }.padding(vertical = 8.dp)) {
                    Text((if (draft.isManual && draft.value == address) "✓ " else "") + address.line1)
                    Text(listOfNotNull(meters?.let { "${it.toInt()} m" }, address.line2.takeIf { it.isNotBlank() }).joinToString(" · "), fontSize = 12.sp)
                }
                val favorite = address in draft.favorites
                TextButton(onClick = {
                    onChange(draft.copy(favorites = if (favorite) draft.favorites - address else draft.favorites + address))
                }) { Text(if (favorite) "Hapus favorit" else "Favorit") }
            }
        }
        if (showNearby && nearby?.isEmpty() == true) Text("Alamat sekitar tidak tersedia. Cari alamat atau isi manual.")
    }
}
