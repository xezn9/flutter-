package com.dptshell.protector.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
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
import com.dptshell.protector.ui.theme.IosPurple
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.dptshell.protector.Settings
import com.dptshell.protector.github.GithubClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    val page = rememberGraphicsLayer()
    val scrollState = rememberScrollState()

    Box(Modifier.fillMaxSize()) {
      // نسجّل محتوى الصفحة في طبقة ليعيد المستطيل العلوي رسمه مضبباً
      Box(
          Modifier
              .fillMaxSize()
              .drawWithContent {
                  page.record { this@drawWithContent.drawContent() }
                  drawLayer(page)
              }
              .background(Color.Black)
      ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // زر الرجوع صار عنصراً عادياً ضمن المحتوى القابل للتمرير فيصعد معه بدل أن يبقى عائماً،
            // ووُضع على اليمين (Arrangement.Start تحت اتجاه RTL تعني اليمين) بدل اليسار
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                GlassButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.KeyboardArrowRight, contentDescription = "رجوع", modifier = Modifier.requiredSize(30.dp))
                }
            }

            // العنوان عنصر عادي داخل المحتوى القابل للتمرير، فيصعد معه بدل أن يبقى ثابتاً بالأعلى
            Text(
                "الإعدادات",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )

            Column(
                modifier = Modifier
                    .glass()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            Text(
                "أنشئ Personal Access Token من GitHub بصلاحيات repo + workflow فقط (هذا كل ما يحتاجه التطبيق)، " +
                    "وتأكد أن مشروع dpt-shell على الفرع المحدد فيه ملف .github/workflows/$workflowFile",
                style = MaterialTheme.typography.bodySmall
            )

            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = { Text("GitHub Token") },
                singleLine = true,
                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { showToken = !showToken }) {
                        Text(if (showToken) "إخفاء" else "إظهار")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GlassButton(
                    onClick = {
                        // GitHub's classic-token page accepts ?scopes=... and pre-checks
                        // only the boxes the app actually needs - nothing more.
                        val url = "https://github.com/settings/tokens/new" +
                            "?scopes=repo,workflow&description=dpt-shell-app"
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("إنشاء Token جديد (repo + workflow)")
                }
                Text(
                    "يفتح متصفحك صفحة GitHub مع تفعيل صلاحيتي repo و workflow مسبقاً. " +
                        "GitHub لا يسمح بإصدار التوكن تلقائياً بدون ضغطك على Generate token - هذا مقصود لحمايتك. " +
                        "بعد إنشائه، انسخه والصقه بالأعلى. تعمّدت عدم طلب \"كل الصلاحيات\": هاتان الصلاحيتان " +
                        "تكفي التطبيق تماماً، وتوكن أضيق صلاحية أقل خطورة لو تسرّب.",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            OutlinedTextField(
                value = owner,
                onValueChange = { owner = it },
                label = { Text("اسم المستخدم/المنظمة (owner)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = repo,
                onValueChange = { repo = it },
                label = { Text("اسم المستودع (repo)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GlassButton(
                    onClick = { loadRepos() },
                    enabled = !repoListLoading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (repoListLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("اختيار المستودع من حسابي")
                }
                repoListError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }

            OutlinedTextField(
                value = branch,
                onValueChange = { branch = it },
                label = { Text("الفرع (branch)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = workflowFile,
                onValueChange = { workflowFile = it },
                label = { Text("اسم ملف الـ workflow") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            GlassButton(
                tint = IosPurple.copy(alpha = 0.6f),
                onClick = {
                    settings.token = token
                    settings.owner = owner
                    settings.repo = repo
                    settings.branch = branch
                    settings.workflowFile = workflowFile
                    onBack()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("حفظ")
            }
            }
        }
      }

      TopBlurBar(
          source = page,
          scroll = { scrollState.value },
          alpha = { 1f },
          modifier = Modifier.align(Alignment.TopCenter)
      )
    }

    if (showRepoPicker) {
        AlertDialog(
            onDismissRequest = { showRepoPicker = false },
            confirmButton = {
                TextButton(onClick = { showRepoPicker = false }) { Text("إغلاق") }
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
