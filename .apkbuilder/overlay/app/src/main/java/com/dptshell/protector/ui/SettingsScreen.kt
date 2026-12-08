package com.dptshell.protector.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.dptshell.protector.Settings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(settings: Settings, onBack: () -> Unit) {
    var token by remember { mutableStateOf(settings.token) }
    var owner by remember { mutableStateOf(settings.owner) }
    var repo by remember { mutableStateOf(settings.repo) }
    var branch by remember { mutableStateOf(settings.branch) }
    var workflowFile by remember { mutableStateOf(settings.workflowFile) }
    var showToken by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("إعدادات GitHub") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "أنشئ Personal Access Token من GitHub بصلاحيات repo + workflow، " +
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

            Button(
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
