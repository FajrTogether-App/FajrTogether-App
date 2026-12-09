package com.fajr.together.ui.diagnostics

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fajr.together.data.DiagnosticReport

@Composable
fun DiagnosticsDialog(
    report: DiagnosticReport?,
    isRunning: Boolean,
    onRunDiagnostics: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.BugReport,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "تشخيص الربط السحابي",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isRunning) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 16.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Text("جاري فحص المصادقة والاتصال بـ Firebase...")
                    }
                } else if (report != null) {
                    DiagnosticRow(
                        title = "1. تهيئة Firebase",
                        ok = report.firebaseInitialized,
                        detail = if (report.firebaseInitialized) "ملف الإعدادات مفعّل" else "ملف google-services.json مفقود"
                    )
                    DiagnosticRow(
                        title = "2. المصادقة المجهولة (Auth)",
                        ok = report.authSignedIn,
                        detail = if (report.authSignedIn) "UID: ${report.authUid.take(10)}..." else report.authError.ifBlank { "فشل تسجيل الدخول المجهول" }
                    )
                    DiagnosticRow(
                        title = "3. اتصال الخادم الحي",
                        ok = report.dbSocketConnected,
                        detail = if (report.dbSocketConnected) "متصل بـ Realtime Database" else "غير متصل (تأكد من الإنترنت ورابط القاعدة)"
                    )
                    DiagnosticRow(
                        title = "4. اختبار القراءة (Read)",
                        ok = report.readTestOk,
                        detail = report.readTestDetails
                    )
                    DiagnosticRow(
                        title = "5. اختبار الكتابة (Write)",
                        ok = report.writeTestOk,
                        detail = report.writeTestDetails
                    )

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "رابط القاعدة:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = report.databaseUrl,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (report != null && !isRunning) {
                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(report.toShareableText()))
                            Toast.makeText(context, "تم نسخ تقرير التشخيص", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("نسخ")
                    }
                }
                Button(onClick = onRunDiagnostics, enabled = !isRunning) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("إعادة الفحص")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )
}

@Composable
private fun DiagnosticRow(
    title: String,
    ok: Boolean,
    detail: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.background
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.Error,
                contentDescription = null,
                tint = if (ok) Color(0xFF81C784) else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                )
            }
        }
    }
}
