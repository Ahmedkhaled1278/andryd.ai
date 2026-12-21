package ai.androidassistant.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.ui.graphics.vector.ImageVector

enum class AppTab(
    val label: String,
    val shortLabel: String,
    val tag: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CHAT("المحادثة والوكيل", "المحادثة", "nav_chat", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat),
    STUDIO("استوديو التطبيقات", "التطبيقات", "nav_studio", Icons.Filled.Widgets, Icons.Outlined.Widgets),
    MEMORY("الذاكرة والوعي", "الذاكرة", "nav_memory", Icons.Filled.Psychology, Icons.Outlined.Psychology),
    PHONE("الهاتف", "الهاتف", "nav_phone_master", Icons.Filled.PhoneAndroid, Icons.Outlined.PhoneAndroid),
    SETTINGS("الإعدادات", "الإعدادات", "nav_settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}
