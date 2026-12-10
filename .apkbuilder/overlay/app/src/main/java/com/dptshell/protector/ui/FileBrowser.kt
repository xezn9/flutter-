package com.dptshell.protector.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.dptshell.protector.ui.theme.*
import java.io.File

/**
 * متصفح ملفات مدمج داخل التطبيق (بدل منتقي النظام): يظهر كـ bottom sheet يتمدد تقريباً
 * على كامل الشاشة تحت العنوان، بنفس هوية التطبيق (خلفية داكنة، مقبض سحب علوي).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileBrowserSheet(onPick: (File) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val rootDir = remember { Environment.getExternalStorageDirectory() }
    val downloadsDir = remember { Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) }
    var currentDir by remember { mutableStateOf(rootDir) }
    var hasAccess by remember { mutableStateOf(hasFullStorageAccess(context)) }

    // التحقق من الإذن مجدداً عند الرجوع من شاشة إعدادات النظام
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) hasAccess = hasFullStorageAccess(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasAccess = granted }

    // الإغلاق مسموح فقط من الشريط الأبيض
    var allowClose by remember { mutableStateOf(false) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || allowClose }
    )
    val dragState = rememberDraggableState { dragY = (dragY + it).coerceAtLeast(0f) }
    fun close() {
        allowClose = true
        scope.launch {
            sheetState.hide()
            onDismiss()
        }
    }

    // القياسات مأخوذة من الصورة المرجعية (عرضها 900) وتتناسب مع عرض أي شاشة
    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val unit = window.width / 900f
    val sheetHeight = with(density) { (window.height - 398 * unit).toDp() }
    fun ref(v: Int) = with(density) { (v * unit).toDp() }

    ModalBottomSheet(
        onDismissRequest = { if (allowClose) onDismiss() },
        sheetGesturesEnabled = false,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
        sheetState = sheetState,
        containerColor = IosRowBg,
        shape = SheetShape,
        scrimColor = Color.Transparent,
        tonalElevation = 0.dp,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        dragHandle = null,
        modifier = Modifier.offset { IntOffset(0, dragY.roundToInt()) }
    ) {
        BackHandler {
            if (currentDir.absolutePath != rootDir.absolutePath) {
                currentDir = currentDir.parentFile ?: rootDir
            }
        }

        // الارتفاع على المحتوى وليس على الـ sheet، حتى يبقى لاصقاً بأسفل الشاشة
        Column(Modifier.fillMaxWidth().height(sheetHeight).padding(horizontal = 12.dp)) {
            // مساحة لمس أكبر من الشريط حتى يسهل سحبه
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .draggable(
                        state = dragState,
                        orientation = Orientation.Vertical,
                        onDragStopped = { velocity ->
                            if (dragY > window.height * 0.12f || velocity > 1200f) close()
                            else animate(dragY, 0f) { value, _ -> dragY = value }
                        }
                    )
                    .clickable(interactionSource = null, indication = null) { close() }
                    .padding(start = ref(100), end = ref(100), top = ref(27), bottom = ref(24))
            ) {
                Box(
                    Modifier
                        .size(width = ref(200), height = ref(20))
                        .background(Color.White, RoundedCornerShape(50))
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentDir.absolutePath != rootDir.absolutePath) {
                    IconButton(onClick = { currentDir = currentDir.parentFile ?: rootDir }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    }
                } else {
                    Spacer(Modifier.width(48.dp))
                }
                Text(
                    text = if (currentDir.absolutePath == rootDir.absolutePath) "التخزين الداخلي" else currentDir.name,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                if (hasAccess && currentDir.absolutePath != downloadsDir.absolutePath) {
                    TextButton(onClick = { currentDir = downloadsDir }) {
                        Text("التنزيلات", color = IosPurple, fontSize = 13.sp)
                    }
                }
            }
            HorizontalDivider(color = IosDivider, thickness = 0.6.dp)

            if (!hasAccess) {
                PermissionRequest(
                    onGrant = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        } else {
                            legacyPermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                        }
                    }
                )
            } else {
                val entries = remember(currentDir) { listEntries(currentDir) }
                if (entries.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "لا توجد مجلدات أو ملفات APK/AAB هنا",
                            color = IosSecondaryText,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                        items(entries, key = { it.absolutePath }) { entry ->
                            FileRow(entry) {
                                if (entry.isDirectory) currentDir = entry else onPick(entry)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(8.dp))
        }
    }
}

/** زوايا علوية كبيرة، والحافتان تطلعان شوي خارج الشاشة مثل الصورة المرجعية. */
private object SheetShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val out = size.width * 10f / 900f
        val r = CornerRadius(size.width * 215f / 900f)
        return Outline.Rounded(
            RoundRect(
                left = -out, top = 0f, right = size.width + out, bottom = size.height,
                topLeftCornerRadius = r, topRightCornerRadius = r
            )
        )
    }
}

@Composable
private fun PermissionRequest(onGrant: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 48.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.Lock, contentDescription = null, tint = IosSecondaryText, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(12.dp))
        Text(
            "يحتاج متصفح الملفات إذن الوصول لتخزين الجهاز حتى يقدر يوصل لملفات APK أو AAB",
            color = IosSecondaryText,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onGrant,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = IosPurple, contentColor = Color.White)
        ) { Text("السماح بالوصول") }
    }
}

@Composable
private fun FileRow(file: File, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (file.isDirectory) Icons.Default.Folder else Icons.Default.Android,
            contentDescription = null,
            tint = if (file.isDirectory) IosBlue else IosGreen,
            modifier = Modifier.size(26.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            file.name,
            color = Color.White,
            fontSize = 15.sp,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        if (!file.isDirectory) {
            Text(formatSize(file.length()), color = IosSecondaryText, fontSize = 12.sp)
        }
    }
}

private fun formatSize(bytes: Long): String {
    val kb = bytes / 1024.0
    return if (kb < 1024) "%.0f ك.ب".format(kb) else "%.1f م.ب".format(kb / 1024)
}

private fun hasFullStorageAccess(context: Context): Boolean = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Environment.isExternalStorageManager()
    else -> ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_EXTERNAL_STORAGE
    ) == PackageManager.PERMISSION_GRANTED
}

/** مجلدات أولاً ثم ملفات apk/aab فقط، أبجدياً، مع تجاهل العناصر المخفية. */
private fun listEntries(dir: File): List<File> {
    val children = dir.listFiles() ?: return emptyList()
    return children.filter { f ->
        !f.name.startsWith(".") &&
            (f.isDirectory || f.extension.equals("apk", ignoreCase = true) || f.extension.equals("aab", ignoreCase = true))
    }.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
}
