package com.sintelis.timemark.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.sintelis.timemark.data.rememberAsyncBitmap
import com.sintelis.timemark.domain.CapturedSlotPhoto
import com.sintelis.timemark.domain.PhotoSlot
import com.sintelis.timemark.domain.ScheduleCalculator
import com.sintelis.timemark.domain.ScheduleRow
import com.sintelis.timemark.domain.SessionState
import java.io.File

@Composable
fun ScheduleGridScreen(
    session: SessionState,
    listState: LazyListState? = null,
    focusRowId: String? = null,
    onFocusConsumed: () -> Unit = {},
    onPickWorkDate: (String) -> Unit,
    onPickGlobalStartTime: (Int) -> Unit,
    onOpenAddRow: () -> Unit,
    onClearAllRows: () -> Unit,
    onOpenRowCamera: (row: ScheduleRow, slot: PhotoSlot) -> Unit,
    onOpenCellPreview: (row: ScheduleRow, slot: PhotoSlot) -> Unit,
    onDeleteSlotDirect: (row: ScheduleRow, slot: PhotoSlot) -> Unit,
    onEditRow: (ScheduleRow) -> Unit,
    onDeleteRowDirect: (ScheduleRow) -> Unit,
    onToggleInspection: (row: ScheduleRow, enabled: Boolean) -> Unit,
    onAddInspectionPhoto: (row: ScheduleRow) -> Unit,
    onOpenInspectionPreview: (row: ScheduleRow, index: Int) -> Unit,
    onDeleteInspectionPhoto: (row: ScheduleRow, index: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showCreditDialog by remember { mutableStateOf(false) }
    val startHh = ((session.globalStartMinuteOfDay % 1440) + 1440) % 1440 / 60
    val startMm = ((session.globalStartMinuteOfDay % 1440) + 1440) % 1440 % 60
    val startLabel = String.format(java.util.Locale.US, "%02d:%02d", startHh, startMm)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CanvasDark)
    ) {
        // Header Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceDark)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Timemark Sintelis",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = ScheduleCalculator.formatIndonesianDateOnly(session.workDateIso),
                            fontSize = 12.sp,
                            color = TimemarkGold,
                            modifier = Modifier.clickable {
                                showAndroidDatePicker(context, session.workDateIso, onPickWorkDate)
                            }
                        )
                        Text("·", color = Color(0xFF64748B))
                        Text(
                            text = "Mulai $startLabel",
                            fontSize = 12.sp,
                            color = TimemarkOrange,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable {
                                showAndroidTimePicker(
                                    context,
                                    session.globalStartMinuteOfDay,
                                    onPickGlobalStartTime
                                )
                            }
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showCreditDialog = true }) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = "Tentang Aplikasi",
                            tint = Color(0xFF94A3B8)
                        )
                    }
                    if (session.rows.isNotEmpty()) {
                        TextButton(onClick = onClearAllRows) {
                            Text("Reset Baris", color = Color(0xFF94A3B8), fontSize = 12.sp)
                        }
                    }
                }
            }

            Button(
                onClick = onOpenAddRow,
                colors = ButtonDefaults.buttonColors(containerColor = TimemarkOrange),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Tambah Baris Aset", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (session.rows.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = TimemarkOrange,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        "Belum ada baris pekerjaan",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        "Tekan '+ Tambah Baris Aset' untuk memilih jenis aset Sintelis dan menyiapkan preset foto 0%, 50%, dan 100%.",
                        fontSize = 13.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
            }
        } else {
            val listState = listState ?: rememberLazyListState()
            // Scroll ke baris terbaru hanya saat jumlah baris bertambah (bukan saat buka sesi/hapus).
            var lastCount by remember { mutableStateOf(session.rows.size) }
            LaunchedEffect(session.rows.size) {
                if (session.rows.size > lastCount) listState.animateScrollToItem(session.rows.size - 1)
                lastCount = session.rows.size
            }
            // Setelah foto diambil (semua aset/mode), kembali ke baris sumber bila belum terlihat.
            LaunchedEffect(focusRowId) {
                if (focusRowId != null) {
                    val idx = session.rows.indexOfFirst { it.rowId == focusRowId }
                    if (idx >= 0 && idx !in listState.layoutInfo.visibleItemsInfo.map { it.index }) {
                        listState.animateScrollToItem(idx)
                    }
                    onFocusConsumed()
                }
            }
            val railScope = rememberCoroutineScope()
            Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = 12.dp, top = 12.dp, end = if (session.rows.size > 4) 40.dp else 12.dp,
                    bottom = 12.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(session.rows, key = { it.rowId }) { row ->
                    SwipeToRevealDeleteRow(
                        rowId = row.rowId,
                        onDelete = { onDeleteRowDirect(row) }
                    ) { isSwipedOpen, closeSwipe ->
                        ScheduleRowCard(
                            workDateIso = session.workDateIso,
                            row = row,
                            onClickRow = {
                                if (isSwipedOpen()) {
                                    closeSwipe()
                                } else {
                                    val targetSlot = ScheduleCalculator.firstEmptySlot(row)
                                    onOpenRowCamera(row, targetSlot)
                                }
                            },
                            onClickCell = { slot ->
                                if (isSwipedOpen()) {
                                    closeSwipe()
                                } else if (row.photoFor(slot) != null) {
                                    onOpenCellPreview(row, slot)
                                } else {
                                    onOpenRowCamera(row, slot)
                                }
                            },
                            onDeleteCell = { slot -> onDeleteSlotDirect(row, slot) },
                            onEditRow = { onEditRow(row) },
                            onToggleInspection = { enabled -> onToggleInspection(row, enabled) },
                            onAddInspectionPhoto = { onAddInspectionPhoto(row) },
                            onOpenInspectionPreview = { idx -> onOpenInspectionPreview(row, idx) },
                            onDeleteInspectionPhoto = { idx -> onDeleteInspectionPhoto(row, idx) }
                        )
                    }
                }
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenAddRow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tambah Baris Aset", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "Dika Armansyah · NIPP 72347",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                }
            }
            // Floating fast-scroll pill: drag kontinu dalam piksel, thumb ikut scroll offset.
            if (session.rows.size > 4) {
                val rowCount = session.rows.size
                val density = LocalDensity.current
                val layoutInfo = listState.layoutInfo
                val viewportPx = layoutInfo.viewportSize.height
                val visible = layoutInfo.visibleItemsInfo
                val averageItemPx = if (visible.isNotEmpty()) {
                    visible.map { it.size }.average().toFloat()
                } else {
                    with(density) { 120.dp.toPx() }
                }
                val contentPx = averageItemPx * (rowCount + 1) // + item footer tambah baris
                val maxScrollPx = (contentPx - viewportPx).coerceAtLeast(0f)
                val trackPx = viewportPx.coerceAtLeast(1)
                val trackHeightDp = with(density) { trackPx.toDp() }
                val thumbFraction = ScheduleCalculator.railThumbFraction(viewportPx, contentPx)
                val thumbHeightDp = (trackHeightDp * thumbFraction).coerceAtLeast(28.dp)
                val scrollFraction = ScheduleCalculator.railScrollFraction(
                    firstIndex = listState.firstVisibleItemIndex,
                    scrollOffsetPx = listState.firstVisibleItemScrollOffset,
                    averageItemHeightPx = averageItemPx,
                    maxScrollPx = maxScrollPx
                )
                val thumbOffsetDp = (trackHeightDp - thumbHeightDp) * scrollFraction
                var dragging by remember { mutableStateOf(false) }

                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 6.dp)
                        .width(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    IconButton(onClick = {
                        railScope.launch { listState.animateScrollToItem(0) }
                    }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Ke atas",
                            tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
                    }
                    Box(
                        modifier = Modifier
                            .height(trackHeightDp)
                            .width(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0x33111827))
                            .pointerInput(rowCount, viewportPx, averageItemPx) {
                                detectVerticalDragGestures(
                                    onDragStart = { dragging = true },
                                    onDragEnd = { dragging = false },
                                    onDragCancel = { dragging = false }
                                ) { change, dragAmount ->
                                    change.consume()
                                    val deltaPx = ScheduleCalculator.railScrollDeltaPx(
                                        dragPx = dragAmount,
                                        maxScrollPx = maxScrollPx,
                                        trackHeightPx = trackPx.toFloat()
                                    )
                                    if (deltaPx != 0f) listState.dispatchRawDelta(deltaPx)
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset(y = thumbOffsetDp)
                                .size(width = 8.dp, height = thumbHeightDp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (dragging) TimemarkOrange else TimemarkOrange.copy(alpha = 0.75f))
                        )
                        if (dragging) {
                            Text(
                                "Baris ${listState.firstVisibleItemIndex + 1}/$rowCount",
                                fontSize = 9.sp,
                                color = Color.White,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-14).dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(TimemarkOrange)
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                    IconButton(onClick = {
                        railScope.launch { listState.animateScrollToItem(rowCount - 1) }
                    }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Ke bawah",
                            tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
                    }
                }
            }
            }
        }
    }

    if (showCreditDialog) {
        AlertDialog(
            onDismissRequest = { showCreditDialog = false },
            title = { Text("Timemark Sintelis", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Versi 1.0.0", fontSize = 13.sp, color = TimemarkOrange, fontWeight = FontWeight.SemiBold)
                    Text("Dikembangkan oleh: Dika Armansyah", fontSize = 13.sp, color = Color.White)
                    Text("NIPP: 72347", fontSize = 13.sp, color = TimemarkGold, fontWeight = FontWeight.SemiBold)
                    Text("UPT Resor Sintelis 1.21 Bogor", fontSize = 12.sp, color = Color(0xFF94A3B8))
                }
            },
            confirmButton = {
                TextButton(onClick = { showCreditDialog = false }) { Text("Tutup") }
            }
        )
    }
}

@Composable
private fun SwipeToRevealDeleteRow(
    rowId: String,
    onDelete: () -> Unit,
    content: @Composable (isSwipedOpen: () -> Boolean, closeSwipe: () -> Unit) -> Unit
) {
    val scope = rememberCoroutineScope()
    val maxRevealPx = with(LocalDensity.current) { 84.dp.toPx() }
    val offsetX = remember(rowId) { Animatable(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(TimemarkRed),
            contentAlignment = Alignment.CenterEnd
        ) {
            Column(
                modifier = Modifier
                    .width(84.dp)
                    .fillMaxHeight()
                    .clickable {
                        scope.launch { offsetX.snapTo(0f) }
                        onDelete()
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Hapus Baris",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Hapus",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(rowId, maxRevealPx) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, dragAmount ->
                            val next = (offsetX.value + dragAmount).coerceIn(-maxRevealPx, 0f)
                            scope.launch { offsetX.snapTo(next) }
                        },
                        onDragEnd = {
                            val target = if (offsetX.value < -maxRevealPx * 0.4f) -maxRevealPx else 0f
                            scope.launch { offsetX.animateTo(target) }
                        },
                        onDragCancel = {
                            val target = if (offsetX.value < -maxRevealPx * 0.4f) -maxRevealPx else 0f
                            scope.launch { offsetX.animateTo(target) }
                        }
                    )
                }
        ) {
            content(
                { offsetX.value < -4f },
                { scope.launch { offsetX.animateTo(0f) } }
            )
        }
    }
}

@Composable
private fun ScheduleRowCard(
    workDateIso: String,
    row: ScheduleRow,
    onClickRow: () -> Unit,
    onClickCell: (PhotoSlot) -> Unit,
    onDeleteCell: (PhotoSlot) -> Unit,
    onEditRow: () -> Unit,
    onToggleInspection: (Boolean) -> Unit,
    onAddInspectionPhoto: () -> Unit,
    onOpenInspectionPreview: (Int) -> Unit,
    onDeleteInspectionPhoto: (Int) -> Unit
) {
    val firstEmpty = ScheduleCalculator.firstEmptySlot(row)
    val totalSlots = row.totalSlotsCount()
    val allDone = row.capturedCount() == totalSlots
    val activeSlots = PhotoSlot.ordered()
    val inspectionList = row.allInspectionPhotos()
    val durMinutes = row.effectiveDurationMinutes()
    val subtitle = remember(row.assetName, row.isPerCore, row.coreCount, row.baseMinutes, durMinutes,
        row.startMinuteOfDay, row.durationMinutes) {
        if (row.isPerCore) {
            "${row.assetName} (${row.coreCount} core × ${row.baseMinutes}m) · $durMinutes mnt"
        } else {
            "${row.assetName} · $durMinutes mnt" +
                if (ScheduleCalculator.endMinuteOfDay(row) >= ScheduleCalculator.DAY_END_MINUTE) " · dipotong 23:59" else ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceDark)
            .border(
                width = 1.dp,
                color = if (allDone) TimemarkGreen.copy(alpha = 0.55f) else Color(0xFF334155),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClickRow)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${row.orderNumber}. ${row.labelName}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (allDone) TimemarkGreen.copy(alpha = 0.2f)
                            else CardDark
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        "${row.capturedCount()}/$totalSlots",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (allDone) TimemarkGreen else Color.White
                    )
                }
                IconButton(
                    onClick = onEditRow,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit Baris",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // 3 Columns: 0% | 50% | 100%
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            activeSlots.forEach { slot ->
                val photo = row.photoFor(slot)
                val slotTime = remember(photo?.capturedAtTimestamp, workDateIso,
                    row.startMinuteOfDay, row.durationMinutes, slot) {
                    photo?.let { ScheduleCalculator.exifTimeHHmm(it.capturedAtTimestamp) }
                        ?: ScheduleCalculator.formatTimeHHmm(
                            ScheduleCalculator.slotDateTime(workDateIso, row, slot)
                        )
                }
                val isNextTarget = !allDone && photo == null && slot == firstEmpty

                SlotCell(
                    slot = slot,
                    timeLabel = slotTime,
                    photoPath = photo?.localPath,
                    cacheKeyHint = photo?.captureVersion ?: 0L,
                    isNextTarget = isNextTarget,
                    compactMode = false,
                    onClick = { onClickCell(slot) },
                    onDelete = { onDeleteCell(slot) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Option row below 0/50/100 to enable/disable Inspection photos
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(CanvasDark)
                .clickable { onToggleInspection(!row.includeInspection) }
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Tambah Foto Pemeriksaan",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
                Text(
                    if (row.includeInspection) {
                        "Aktif (${inspectionList.size} foto) · Tanpa jam (tanggal saja)"
                    } else {
                        "Nonaktif · Hanya 0%, 50%, 100%"
                    },
                    fontSize = 11.sp,
                    color = Color(0xFF94A3B8)
                )
            }
            Switch(
                checked = row.includeInspection,
                onCheckedChange = onToggleInspection
            )
        }

        // Inspection photo section below the ON/OFF option
        if (row.includeInspection) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CanvasDark)
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (inspectionList.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(
                            items = inspectionList,
                            key = { index, photo -> "${photo.localPath}_$index" }
                        ) { index, photo ->
                            InspectionPhotoTile(
                                indexOneBased = index + 1,
                                photo = photo,
                                onClick = { onOpenInspectionPreview(index) },
                                onDelete = { onDeleteInspectionPhoto(index) }
                            )
                        }
                    }
                }

                Button(
                    onClick = onAddInspectionPhoto,
                    colors = ButtonDefaults.buttonColors(containerColor = TimemarkOrange),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (inspectionList.isEmpty()) Icons.Filled.CameraAlt else Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (inspectionList.isEmpty()) {
                            "Ambil Foto Pemeriksaan"
                        } else {
                            "Tambah Foto Pemeriksaan (+1)"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun InspectionPhotoTile(
    indexOneBased: Int,
    photo: CapturedSlotPhoto,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val thumbnail = rememberAsyncBitmap(photo.localPath, maxDimensionPx = 220, cacheKeyHint = photo.captureVersion)
    Box(
        modifier = Modifier
            .size(84.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceDark)
            .border(1.dp, TimemarkGreen.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        if (thumbnail != null) {
            Image(
                bitmap = thumbnail,
                contentDescription = "Foto Pemeriksaan #$indexOneBased",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(4.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.7f))
                .padding(horizontal = 5.dp, vertical = 2.dp)
        ) {
            Text(
                "Periksa #$indexOneBased",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(TimemarkRed)
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Hapus Foto Pemeriksaan",
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

@Composable
private fun SlotCell(
    slot: PhotoSlot,
    timeLabel: String,
    photoPath: String?,
    cacheKeyHint: Long,
    isNextTarget: Boolean,
    compactMode: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thumbnail = rememberAsyncBitmap(
        photoPath,
        maxDimensionPx = 160,
        cacheKeyHint = cacheKeyHint
    )
    // Tidak ada File.exists() di main thread; keberadaan foto dicerminkan oleh thumbnail.
    val hasPhoto = photoPath != null && thumbnail != null
    val borderColor = when {
        isNextTarget -> TimemarkOrange
        hasPhoto -> TimemarkGreen.copy(alpha = 0.65f)
        else -> Color(0xFF334155)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CanvasDark)
            .border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isNextTarget) TimemarkOrange.copy(alpha = 0.2f)
                    else CardDark
                )
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                slot.label,
                fontSize = if (compactMode) 10.sp else 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isNextTarget) TimemarkOrange else Color.White,
                maxLines = 1
            )
            Text(
                timeLabel,
                fontSize = if (compactMode) 9.sp else 11.sp,
                fontWeight = FontWeight.Medium,
                color = if (isNextTarget) TimemarkGold else Color(0xFFCBD5E1),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp),
            contentAlignment = Alignment.Center
        ) {
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail,
                    contentDescription = "Foto ${slot.label}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(TimemarkRed)
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Hapus & Rollback",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(TimemarkGreen)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (isNextTarget) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = null,
                            tint = TimemarkOrange,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            "Ambil Foto",
                            fontSize = if (compactMode) 10.sp else 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TimemarkOrange
                        )
                    } else {
                        Text(
                            "Kosong",
                            fontSize = if (compactMode) 10.sp else 11.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                }
            }
        }
    }
}
