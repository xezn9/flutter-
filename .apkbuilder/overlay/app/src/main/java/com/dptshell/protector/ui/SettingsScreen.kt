package com.dptshell.protector.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.dptshell.protector.Settings
import com.dptshell.protector.github.GithubClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ───────────── ألوان تصميم Krung Travel ─────────────
private val KtPeach = Color(0xFFF7D9C6)
private val KtPeachMid = Color(0xFFFBE7DA)
private val KtCream = Color(0xFFFDF0E7)
private val KtInk = Color(0xFF1D1A1C)
private val KtInk2 = Color(0xFF5C5156)
private val KtInk3 = Color(0xFF8A7F83)
private val KtRed = Color(0xFFFF4D5E)

private val HeroHeight = 500.dp
private val CardOverlap = 110.dp

/** مرحلة من حركة الدخول: تبدأ عند [start] وتستمر [len] من 0..1 */
private fun stage(v: Float, start: Float, len: Float): Float =
    FastOutSlowInEasing.transform(((v - start) / len).coerceIn(0f, 1f))

private fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** يرفع العنصر فوق ما قبله بمقدار [amount] بدون ترك فراغ في الأسفل */
private fun Modifier.overlapUp(amount: Dp): Modifier = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val o = amount.roundToPx()
    layout(p.width, (p.height - o).coerceAtLeast(0)) { p.place(0, -o) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(settings: Settings, onBack: () -> Unit) {
    var token by remember { mutableStateOf(settings.token) }
    var owner by remember { mutableStateOf(settings.owner) }
    var repo by remember { mutableStateOf(settings.repo) }
    var branch by remember { mutableStateOf(settings.branch) }
    var workflowFile by remember { mutableStateOf(settings.workflowFile) }
    var showToken by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var repoListLoading by remember { mutableStateOf(false) }
    var repoListError by remember { mutableStateOf<String?>(null) }
    var repoOptions by remember { mutableStateOf<List<GithubClient.RepoInfo>>(emptyList()) }
    var showRepoPicker by remember { mutableStateOf(false) }

    fun loadRepos() {
        if (token.isBlank()) {
            repoListError = "أدخل الـ Token أولاً"
            return
        }
        repoListError = null
        repoListLoading = true
        scope.launch {
            try {
                val repos = withContext(Dispatchers.IO) {
                    // owner/repo are irrelevant for listing the account's own repos
                    GithubClient(token, "", "").listMyRepos()
                }
                repoOptions = repos
                showRepoPicker = true
            } catch (e: Exception) {
                repoListError = "تعذر جلب المستودعات: ${e.message}"
            } finally {
                repoListLoading = false
            }
        }
    }

    fun save() {
        settings.token = token
        settings.owner = owner
        settings.repo = repo
        settings.branch = branch
        settings.workflowFile = workflowFile
        onBack()
    }

    // الخلفية فاتحة بالأسفل، فنجعل أيقونات شريط التنقل داكنة طوال بقاء هذه الشاشة
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previous = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightNavigationBars = true
        onDispose { controller?.isAppearanceLightNavigationBars = previous ?: false }
    }

    val scrollState = rememberScrollState()
    val intro = remember { Animatable(0f) }
    LaunchedEffect(Unit) { intro.animateTo(1f, tween(1500, easing = LinearEasing)) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(KtPeach, KtPeachMid, KtCream)))
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(scrollState)
        ) {
            SettingsHero(scroll = scrollState, intro = { intro.value }, onBack = onBack)

            // ───────────── البطاقة البيضاء (مثل بطاقة البحث) ─────────────
            val cardShape = RoundedCornerShape(26.dp)
            Column(
                Modifier
                    .padding(horizontal = 20.dp)
                    .overlapUp(CardOverlap)
                    .graphicsLayer {
                        val p = stage(intro.value, 0.35f, 0.5f)
                        alpha = p
                        translationY = (1f - p) * 30.dp.toPx()
                    }
                    .shadow(24.dp, cardShape, ambientColor = Color(0x4D78463C), spotColor = Color(0x4D78463C))
                    .clip(cardShape)
                    .background(Color.White.copy(alpha = 0.93f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KtField(
                    icon = Icons.Outlined.Key,
                    value = token,
                    onValueChange = { token = it },
                    label = "GitHub Token",
                    hint = "الصلاحيات: repo + workflow",
                    modifier = Modifier.fillMaxWidth(),
                    secret = !showToken,
                    keyboardType = KeyboardType.Password,
                    trailing = {
                        Icon(
                            if (showToken) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (showToken) "إخفاء" else "إظهار",
                            tint = KtInk2,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable { showToken = !showToken }
                                .padding(9.dp)
                        )
                    }
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KtField(
                        icon = Icons.Outlined.Person,
                        value = owner,
                        onValueChange = { owner = it },
                        label = "Owner",
                        hint = "المستخدم / المنظمة",
                        modifier = Modifier.weight(1f)
                    )
                    KtField(
                        icon = Icons.Outlined.FolderOpen,
                        value = repo,
                        onValueChange = { repo = it },
                        label = "Repo",
                        hint = "اسم المستودع",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KtField(
                        icon = Icons.Outlined.AccountTree,
                        value = branch,
                        onValueChange = { branch = it },
                        label = "Branch",
                        hint = "الفرع",
                        modifier = Modifier.weight(1f)
                    )
                    KtField(
                        icon = Icons.Outlined.Description,
                        value = workflowFile,
                        onValueChange = { workflowFile = it },
                        label = "Workflow",
                        hint = "ملف البناء",
                        modifier = Modifier.weight(1f)
                    )
                }
                // الزر الأسود
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp)
                        .height(60.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF111111))
                        .clickable { save() },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("حفظ", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // ───────────── الأقسام أسفل البطاقة ─────────────
            Column(
                Modifier
                    .padding(horizontal = 20.dp)
                    .padding(top = 36.dp),
                verticalArrangement = Arrangement.spacedBy(30.dp)
            ) {
                KtSection("الدخول إلى GitHub") {
                    Text(
                        "أنشئ Personal Access Token من GitHub بصلاحيات repo + workflow فقط (هذا كل ما يحتاجه التطبيق)، " +
                            "وتأكد أن مشروع dpt-shell على الفرع المحدد فيه ملف .github/workflows/$workflowFile",
                        color = KtInk2, fontSize = 14.sp, lineHeight = 24.sp
                    )
                    KtPill(
                        text = "إنشاء Token جديد (repo + workflow)",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            // GitHub's classic-token page accepts ?scopes=... and pre-checks
                            // only the boxes the app actually needs - nothing more.
                            val url = "https://github.com/settings/tokens/new" +
                                "?scopes=repo,workflow&description=dpt-shell-app"
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    )
                    Text(
                        "يفتح متصفحك صفحة GitHub مع تفعيل صلاحيتي repo و workflow مسبقاً. " +
                            "GitHub لا يسمح بإصدار التوكن تلقائياً بدون ضغطك على Generate token - هذا مقصود لحمايتك. " +
                            "بعد إنشائه، انسخه والصقه بالأعلى. تعمّدت عدم طلب \"كل الصلاحيات\": هاتان الصلاحيتان " +
                            "تكفي التطبيق تماماً، وتوكن أضيق صلاحية أقل خطورة لو تسرّب.",
                        color = KtInk3, fontSize = 12.5.sp, lineHeight = 21.sp
                    )
                }

                KtSection("المستودع") {
                    KtPill(
                        text = "اختيار المستودع من حسابي",
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !repoListLoading,
                        loading = repoListLoading,
                        onClick = { loadRepos() }
                    )
                    repoListError?.let {
                        Text(it, color = KtRed, fontSize = 13.sp)
                    }
                }

                Spacer(Modifier.navigationBarsPadding().height(36.dp))
            }
        }
    }

    if (showRepoPicker) {
        AlertDialog(
            onDismissRequest = { showRepoPicker = false },
            containerColor = Color.White,
            titleContentColor = KtInk,
            textContentColor = KtInk,
            shape = RoundedCornerShape(24.dp),
            confirmButton = {
                TextButton(
                    onClick = { showRepoPicker = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = KtInk2)
                ) { Text("إغلاق") }
            },
            title = { Text("اختر مستودعاً", fontFamily = FontFamily.Serif) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (repoOptions.isEmpty()) {
                        Text("لا توجد مستودعات لهذا الحساب", color = KtInk2)
                    }
                    repoOptions.forEach { r ->
                        TextButton(
                            onClick = {
                                owner = r.owner
                                repo = r.name
                                branch = r.defaultBranch
                                showRepoPicker = false
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = KtInk),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (r.isPrivate) "${r.fullName} 🔒" else r.fullName,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        )
    }
}

// ═════════════════════════ الغلاف (Hero) ═════════════════════════

@Composable
private fun SettingsHero(scroll: ScrollState, intro: () -> Float, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(HeroHeight)) {
        HeroBackground(scroll, Modifier.matchParentSize())

        // زر الرجوع (الوحيد المتبقي من الأعلى)
        Box(
            Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 16.dp, top = 12.dp)
                .size(46.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.16f))
                .border(1.2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.KeyboardArrowRight,
                contentDescription = "رجوع",
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }

        // العنوان بتدرج أبيض يتلاشى للأسفل
        Text(
            "الإعدادات",
            style = TextStyle(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.97f), Color.White.copy(alpha = 0.86f), Color.White.copy(alpha = 0.16f))
                ),
                fontSize = 58.sp,
                lineHeight = 66.sp,
                fontWeight = FontWeight.Bold
            ),
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 22.dp, top = 84.dp)
                .graphicsLayer {
                    val p = stage(intro(), 0.05f, 0.5f)
                    val s = (scroll.value / 300.dp.toPx()).coerceIn(0f, 1f)
                    alpha = p * (1f - 0.8f * s)
                    translationY = (1f - p) * 40.dp.toPx()
                }
        )

        CircleRail(
            intro = intro,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(end = 14.dp, top = 96.dp)
        )
    }
}

@Composable
private fun HeroBackground(scroll: ScrollState, modifier: Modifier) {
    val drift by rememberInfiniteTransition(label = "clouds").animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(26000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "drift"
    )
    Box(
        modifier
            .graphicsLayer { translationY = scroll.value * 0.35f } // حركة بطيئة مع التمرير
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        0f to Color(0xFF7C6671),
                        0.22f to Color(0xFFA97579),
                        0.40f to Color(0xFFBF8468),
                        0.58f to Color(0xFF4D353A),
                        0.76f to Color(0xFF120C0E),
                        1f to KtPeach
                    )
                )
                val w = size.width
                val h = size.height
                // غيوم ناعمة تنجرف ببطء
                drawRect(
                    Brush.radialGradient(
                        listOf(Color(0xCCFFECE2), Color(0x59FFECE2), Color.Transparent),
                        center = Offset(w * (0.25f + 0.06f * drift), h * 0.90f),
                        radius = w * 0.85f
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(Color(0x99FFECE2), Color.Transparent),
                        center = Offset(w * (0.85f - 0.06f * drift), h * 0.96f),
                        radius = w * 0.7f
                    )
                )
            }
    )
}

/** الدوائر الصغيرة + الدائرة الكبيرة بالحلقات (بدل صور الوجهات) */
@Composable
private fun CircleRail(intro: () -> Float, modifier: Modifier = Modifier) {
    val big = 108.dp
    val small = 54.dp
    Column(
        modifier
            .drawBehind {
                val a = stage(intro(), 0.4f, 0.5f)
                val c = Offset(size.width / 2f, size.height - big.toPx() / 2f)
                val ringColor = Color.White.copy(alpha = 0.55f * a)
                drawCircle(ringColor, radius = big.toPx() / 2f + 9.dp.toPx(), center = c, style = Stroke(1.6.dp.toPx()))
                drawCircle(ringColor, radius = big.toPx() / 2f + 28.dp.toPx(), center = c, style = Stroke(1.6.dp.toPx()))
                drawCircle(ringColor, radius = big.toPx() / 2f + 50.dp.toPx(), center = c, style = Stroke(1.6.dp.toPx()))
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RailThumb(small, Icons.Outlined.Key, listOf(Color(0xFFC47A5A), Color(0xFF5C3E4A))) { stage(intro(), 0.15f, 0.4f) }
        RailThumb(small, Icons.Outlined.Folder, listOf(Color(0xFFE0A15C), Color(0xFF8A5663))) { stage(intro(), 0.28f, 0.4f) }
        RailThumb(big, Icons.Outlined.Shield, listOf(Color(0xFFFFC671), Color(0xFFE2763F), Color(0xFF8A4A5E))) { stage(intro(), 0.4f, 0.45f) }
    }
}

@Composable
private fun RailThumb(size: Dp, icon: ImageVector, colors: List<Color>, scale: () -> Float) {
    Box(
        Modifier
            .size(size)
            .graphicsLayer { scaleX = scale(); scaleY = scale() }
            .shadow(10.dp, CircleShape, ambientColor = Color(0x473C1E1E), spotColor = Color(0x473C1E1E))
            .clip(CircleShape)
            .background(Brush.linearGradient(colors))
            .border(3.dp, Color.White.copy(alpha = 0.92f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.44f))
    }
}

// ═════════════════════════ المكونات ═════════════════════════

/** خانة بنمط خانات البحث: السطر الكبير هو القيمة (أو اسم الحقل إذا فارغ) والصغير وصف رمادي */
@Composable
private fun KtField(
    icon: ImageVector,
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    hint: String,
    modifier: Modifier = Modifier,
    secret: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Uri,
    trailing: (@Composable () -> Unit)? = null
) {
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val shape = RoundedCornerShape(16.dp)
    val bg by animateColorAsState(if (focused) Color.White else Color.Transparent, label = "fieldBg")
    val elevation by animateDpAsState(if (focused) 10.dp else 0.dp, label = "fieldElevation")
    val valueStyle = TextStyle(
        color = KtInk,
        fontSize = 17.sp,
        fontWeight = FontWeight.Medium,
        textDirection = TextDirection.Ltr,
        textAlign = TextAlign.Right
    )

    Row(
        modifier
            .heightIn(min = 72.dp)
            .shadow(elevation, shape, ambientColor = Color(0x24785046), spotColor = Color(0x24785046))
            .clip(shape)
            .background(bg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                focusRequester.requestFocus()
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = KtInk2, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = valueStyle,
                cursorBrush = SolidColor(KtInk),
                visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { focused = it.isFocused },
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth()) {
                        if (value.isEmpty()) {
                            Text(
                                label,
                                style = valueStyle.copy(color = KtInk.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        inner()
                    }
                }
            )
            Text(
                hint,
                color = KtInk3,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
        trailing?.invoke()
    }
}

/** قسم بعنوان سيريف وبطاقة بيضاء */
@Composable
private fun KtSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            title,
            color = KtInk,
            fontFamily = FontFamily.Serif,
            fontSize = 26.sp,
            fontWeight = FontWeight.Normal
        )
        val shape = RoundedCornerShape(18.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .shadow(20.dp, shape, ambientColor = Color(0x246E3C32), spotColor = Color(0x246E3C32))
                .clip(shape)
                .background(Color.White)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) { content() }
    }
}

/** زر بإطار داكن مثل "See all" */
@Composable
private fun KtPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    val shape = RoundedCornerShape(24.dp)
    val tone = if (enabled) KtInk else KtInk.copy(alpha = 0.35f)
    Row(
        modifier
            .clip(shape)
            .border(1.4.dp, tone, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = KtInk)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = tone, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
    }
}
