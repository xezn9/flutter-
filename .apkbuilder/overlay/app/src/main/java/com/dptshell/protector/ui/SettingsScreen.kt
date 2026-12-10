package com.dptshell.protector.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.ui.viewinterop.AndroidView
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontFamily
import androidx.core.view.WindowCompat
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.dptshell.protector.Settings
import com.dptshell.protector.github.GithubClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ───────── ألوان تصميم Krung Travel ─────────
private val KtPeach = Color(0xFFF7D9C6)
private val KtPeachMid = Color(0xFFFBE7DA)
private val KtCream = Color(0xFFFDF0E7)
private val KtInk = Color(0xFF1D1A1C)
private val KtInk2 = Color(0xFF5C5156)
private val KtInk3 = Color(0xFF8A7F83)
private val KtRed = Color(0xFFFF4D5E)

/** بطاقة بيضاء بزوايا كبيرة وظل ناعم (بدل الزجاج الداكن) */
@Composable
private fun Modifier.ktCard(): Modifier {
    val shape = RoundedCornerShape(24.dp)
    return this
        .shadow(20.dp, shape, ambientColor = Color(0x336E3C32), spotColor = Color(0x336E3C32))
        .clip(shape)
        .background(Color.White.copy(alpha = 0.93f))
}

@Composable
private fun ktFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = KtInk,
    unfocusedTextColor = KtInk,
    cursorColor = KtInk,
    focusedBorderColor = KtInk,
    unfocusedBorderColor = KtInk.copy(alpha = 0.22f),
    focusedLabelColor = KtInk2,
    unfocusedLabelColor = KtInk3
)

private val KtFieldShape = RoundedCornerShape(16.dp)

/** زر بإطار داكن مثل زر "See all" في التصميم */
@Composable
private fun KtOutlineButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(50)
    val tone = if (enabled) KtInk else KtInk.copy(alpha = 0.35f)
    Row(
        modifier
            .heightIn(min = 50.dp)
            .clip(shape)
            .border(1.4.dp, tone, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides tone) { content() }
    }
}

/** خلفية الغروب في أعلى الصفحة مع غيوم تنجرف ببطء، وتتحرك أبطأ من المحتوى */
@Composable
private fun KtHeroBackground(scroll: ScrollState) {
    val drift by rememberInfiniteTransition(label = "clouds").animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(26000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "drift"
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(520.dp)
            .graphicsLayer { translationY = -scroll.value * 0.65f }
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

/**
 * شاشة الإعدادات = ملف krung-travel.html كما هو (assets/krung/index.html) داخل WebView.
 * الذي تغيّر فيه: مسارات الصور صارت محلية (assets/krung/img) + إخفاء الشريط العلوي.
 * زر الإرسال الأسود في بطاقة البحث يفتح نموذج الإعدادات (Token / المستودع / الفرع...).
 */
@Composable
fun SettingsScreen(settings: Settings, onBack: () -> Unit) {
    var showForm by remember { mutableStateOf(false) }
    LightNavBarIcons()
    Box(Modifier.fillMaxSize()) {
        KrungWebView(onOpenForm = { showForm = true })
        if (showForm) {
            BackHandler { showForm = false }
            SettingsForm(settings = settings, onBack = onBack, onClose = { showForm = false })
        }
    }
}

@Composable
private fun LightNavBarIcons() {
    // الخلفية فاتحة بالأسفل، فنجعل أيقونات شريط التنقل داكنة طوال بقاء هذه الشاشة
    val view = LocalView.current
    DisposableEffect(view) {
        var c = view.context
        while (c is ContextWrapper && c !is Activity) c = c.baseContext
        val window = (c as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previous = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightNavigationBars = true
        onDispose { controller?.isAppearanceLightNavigationBars = previous ?: false }
    }
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
private fun KrungWebView(onOpenForm: () -> Unit) {
    val openForm by rememberUpdatedState(onOpenForm)
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                val web = this
                setBackgroundColor(0xFFF7D9C6.toInt())
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                addJavascriptInterface(object {
                    @JavascriptInterface
                    fun openSettings() {
                        web.post { openForm() }
                    }
                }, "AndroidSettings")
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) {
                        view.evaluateJavascript(
                            "(function(){if(window.__ktBound)return;window.__ktBound=true;" +
                                "document.addEventListener('click',function(e){" +
                                "var b=e.target&&e.target.closest&&e.target.closest('.kt-send');" +
                                "if(b){AndroidSettings.openSettings();}},true);})();",
                            null
                        )
                    }
                }
                loadUrl("file:///android_asset/krung/index.html")
            }
        },
        onRelease = { it.destroy() }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsForm(settings: Settings, onBack: () -> Unit, onClose: () -> Unit) {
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

    val scrollState = rememberScrollState()

    Box(Modifier.fillMaxSize()) {
      Box(
          Modifier
              .fillMaxSize()
              .background(Brush.verticalGradient(listOf(KtPeach, KtPeachMid, KtCream)))
      ) {
        KtHeroBackground(scrollState)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(top = 16.dp, bottom = 96.dp), // مساحة إضافية حتى يظهر البناء كاملاً
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // زر الرجوع صار عنصراً عادياً ضمن المحتوى القابل للتمرير فيصعد معه بدل أن يبقى عائماً،
            // ووُضع على اليمين (Arrangement.Start تحت اتجاه RTL تعني اليمين) بدل اليسار
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.KeyboardArrowRight,
                        contentDescription = "رجوع",
                        tint = Color.White,
                        modifier = Modifier.requiredSize(30.dp)
                    )
                }
            }

            // العنوان عنصر عادي داخل المحتوى القابل للتمرير، فيصعد معه بدل أن يبقى ثابتاً بالأعلى
            Text(
                "الإعدادات",
                style = MaterialTheme.typography.headlineLarge.copy(
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.97f), Color.White.copy(alpha = 0.86f), Color.White.copy(alpha = 0.3f))
                    )
                ),
                fontWeight = FontWeight.Bold,
                // العنوان يصغر ويخفت كلما صعدت
                modifier = Modifier.graphicsLayer {
                    val t = (scrollState.value / 120.dp.toPx()).coerceIn(0f, 1f)
                    alpha = 1f - 0.8f * t
                    scaleX = 1f - 0.2f * t
                    scaleY = 1f - 0.2f * t
                    transformOrigin = TransformOrigin(1f, 0.5f) // يثبت من جهة اليمين
                }
            )

            HtmlHero(scrollState)

            Column(
                modifier = Modifier
                    .stackAway(scrollState)
                    .scrollBuild(scrollState, order = 1, move = false, outline = true)
                    .ktCard()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            Text(
                "الدخول إلى GitHub",
                style = MaterialTheme.typography.titleMedium,
                color = KtInk,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.scrollBuild(scrollState, order = 1)
            )
            WordRevealText(
                "أنشئ Personal Access Token من GitHub بصلاحيات repo + workflow فقط (هذا كل ما يحتاجه التطبيق)، " +
                    "وتأكد أن مشروع dpt-shell على الفرع المحدد فيه ملف .github/workflows/$workflowFile",
                scroll = scrollState,
                color = KtInk,
                modifier = Modifier.scrollBuild(scrollState, order = 2)
            )

            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = { Text("GitHub Token") },
                singleLine = true,
                shape = KtFieldShape,
                colors = ktFieldColors(),
                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(
                        onClick = { showToken = !showToken },
                        colors = ButtonDefaults.textButtonColors(contentColor = KtInk2)
                    ) {
                        Text(if (showToken) "إخفاء" else "إظهار")
                    }
                },
                modifier = Modifier.fillMaxWidth().scrollBuild(scrollState, order = 3)
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                KtOutlineButton(
                    onClick = {
                        // GitHub's classic-token page accepts ?scopes=... and pre-checks
                        // only the boxes the app actually needs - nothing more.
                        val url = "https://github.com/settings/tokens/new" +
                            "?scopes=repo,workflow&description=dpt-shell-app"
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    },
                    modifier = Modifier.fillMaxWidth().scrollBuild(scrollState, order = 4)
                ) {
                    Text("إنشاء Token جديد (repo + workflow)")
                }
                WordRevealText(
                    "يفتح متصفحك صفحة GitHub مع تفعيل صلاحيتي repo و workflow مسبقاً. " +
                        "GitHub لا يسمح بإصدار التوكن تلقائياً بدون ضغطك على Generate token - هذا مقصود لحمايتك. " +
                        "بعد إنشائه، انسخه والصقه بالأعلى. تعمّدت عدم طلب \"كل الصلاحيات\": هاتان الصلاحيتان " +
                        "تكفي التطبيق تماماً، وتوكن أضيق صلاحية أقل خطورة لو تسرّب.",
                    scroll = scrollState,
                color = KtInk,
                    modifier = Modifier.scrollBuild(scrollState, order = 5)
                )
            }

            }

            Column(
                modifier = Modifier
                    .stackAway(scrollState)
                    .scrollBuild(scrollState, order = 5, move = false, outline = true)
                    .ktCard()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            Text(
                "المستودع",
                style = MaterialTheme.typography.titleMedium,
                color = KtInk,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.scrollBuild(scrollState, order = 5)
            )

            OutlinedTextField(
                value = owner,
                onValueChange = { owner = it },
                label = { Text("اسم المستخدم/المنظمة (owner)") },
                singleLine = true,
                shape = KtFieldShape,
                colors = ktFieldColors(),
                modifier = Modifier.fillMaxWidth().scrollBuild(scrollState, order = 6)
            )

            OutlinedTextField(
                value = repo,
                onValueChange = { repo = it },
                label = { Text("اسم المستودع (repo)") },
                singleLine = true,
                shape = KtFieldShape,
                colors = ktFieldColors(),
                modifier = Modifier.fillMaxWidth().scrollBuild(scrollState, order = 7)
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                KtOutlineButton(
                    onClick = { loadRepos() },
                    enabled = !repoListLoading,
                    modifier = Modifier.fillMaxWidth().scrollBuild(scrollState, order = 8)
                ) {
                    if (repoListLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = KtInk)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("اختيار المستودع من حسابي")
                }
                repoListError?.let {
                    Text(it, color = KtRed, style = MaterialTheme.typography.bodySmall)
                }
            }

            }

            Column(
                modifier = Modifier
                    .stackAway(scrollState)
                    .scrollBuild(scrollState, order = 8, move = false, outline = true)
                    .ktCard()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            Text(
                "الفرع وملف البناء",
                style = MaterialTheme.typography.titleMedium,
                color = KtInk,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.scrollBuild(scrollState, order = 8)
            )

            OutlinedTextField(
                value = branch,
                onValueChange = { branch = it },
                label = { Text("الفرع (branch)") },
                singleLine = true,
                shape = KtFieldShape,
                colors = ktFieldColors(),
                modifier = Modifier.fillMaxWidth().scrollBuild(scrollState, order = 9)
            )

            OutlinedTextField(
                value = workflowFile,
                onValueChange = { workflowFile = it },
                label = { Text("اسم ملف الـ workflow") },
                singleLine = true,
                shape = KtFieldShape,
                colors = ktFieldColors(),
                modifier = Modifier.fillMaxWidth().scrollBuild(scrollState, order = 10)
            )
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .scrollBuild(scrollState, order = 11)
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF111111))
                    .clickable {
                    settings.token = token
                    settings.owner = owner
                    settings.repo = repo
                    settings.branch = branch
                        settings.workflowFile = workflowFile
                        onBack()
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("حفظ", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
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
            title = { Text("اختر مستودعاً") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (repoOptions.isEmpty()) {
                        Text("لا توجد مستودعات لهذا الحساب")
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
