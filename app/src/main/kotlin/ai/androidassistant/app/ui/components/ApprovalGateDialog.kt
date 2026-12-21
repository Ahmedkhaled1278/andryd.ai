package ai.androidassistant.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ai.androidassistant.app.R
import ai.androidassistant.app.data.ApprovalRequest
import ai.androidassistant.app.ui.theme.JetBrainsMonoFontFamily

@Composable
fun ApprovalGateDialog(
    request: ApprovalRequest,
    isAgentApproval: Boolean,
    onResolve: (Boolean) -> Unit
) {
    AlertDialog(
        onDismissRequest = { onResolve(false) },
        shape = RoundedCornerShape(26.dp),
        icon = {
            IconBadge(
                icon = Icons.Outlined.Shield,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                size = 48.dp,
                iconSize = 24.dp
            )
        },
        title = {
            Text(
                text = "طلب موافقة: ${request.title}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isAgentApproval) {
                        "يطلب وكيل Gemini تنفيذ أداة قد تعدّل بياناتك أو تشغّل إجراءً على الجهاز:"
                    } else {
                        stringResource(R.string.approval_hint)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = request.details,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onResolve(true) },
                modifier = Modifier.testTag("approve_button")
            ) {
                Text(stringResource(R.string.action_approve))
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onResolve(false) },
                modifier = Modifier.testTag("deny_button")
            ) {
                Text(stringResource(R.string.action_deny))
            }
        }
    )
}
