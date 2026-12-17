package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.core.AppLanguage
import com.example.data.Business
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

private const val SHARED_APP_URL =
    "https://ais-pre-o6ikx564sbvuczwhmt44iw-913582186556.asia-northeast1.run.app"

@Composable
fun AppInstallScreen(
    language: AppLanguage,
    activeBusiness: Business?,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val isMr = language == AppLanguage.MARATHI

    val appInfo = remember(context) {
        try {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            val versionName = pkgInfo.versionName ?: "1.0"
            context.packageName to versionName
        } catch (_: Exception) {
            context.packageName to "1.0"
        }
    }

    val pinSupported = remember(context) {
        ShortcutManagerCompat.isRequestPinShortcutSupported(context)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = if (isMr) "अॅप इन्स्टॉल आणि होम स्क्रीन शॉर्टकट" else "App Install & Quick Launch",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isMr) {
                        "होम स्क्रीनवर BizGrow AI CRM शॉर्टकट जोडा किंवा तुमच्या टीमसोबत अॅप लिंक शेअर करा."
                    } else {
                        "Pin BizGrow AI CRM to your home screen, verify Android installation, or share with your team."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 1. Native Android Installation Status Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = BrandEmerald.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Android,
                                        contentDescription = "Android App Installed",
                                        tint = BrandEmerald,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (isMr) "Android अॅप स्थिती" else "Android App Status",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "v${appInfo.second} • ${appInfo.first}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusBadge(if (isMr) "इन्स्टॉल आहे" else "INSTALLED", BrandEmerald)
                    }
                    Text(
                        text = if (isMr) {
                            "BizGrow AI CRM तुमच्या Android डिव्हाइसवर सुरक्षितपणे इन्स्टॉल केलेले आहे."
                        } else {
                            "BizGrow AI CRM is actively installed and running natively on this Android device."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 2. One-Tap Pin App / Workspace to Home Screen
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.InstallMobile,
                            contentDescription = null,
                            tint = BrandBluePrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isMr) "होम स्क्रीनवर अॅप शॉर्टकट इन्स्टॉल करा" else "Install Home Screen Shortcut",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (isMr) {
                            "तुमच्या फोनच्या होम स्क्रीनवर एक-टॅप शॉर्टकट जोडा ज्यामुळे CRM थेट उघडेल."
                        } else {
                            "Add a 1-tap BizGrow AI CRM launcher icon directly onto your device home screen for instant CRM access."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            val resultMsg = pinBizGrowShortcut(
                                context = context,
                                shortcutId = "bizgrow_main_launch",
                                label = "BizGrow AI CRM",
                                isMr = isMr
                            )
                            onNotify(resultMsg)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("install_home_shortcut_button")
                    ) {
                        Icon(Icons.Filled.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isMr) "होम स्क्रीनवर जोडा" else "Add BizGrow to Home Screen")
                    }

                    if (activeBusiness != null) {
                        FilledTonalButton(
                            onClick = {
                                val resultMsg = pinBizGrowShortcut(
                                    context = context,
                                    shortcutId = "bizgrow_biz_${activeBusiness.id}",
                                    label = activeBusiness.name.take(24),
                                    isMr = isMr
                                )
                                onNotify(resultMsg)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("install_business_shortcut_button")
                        ) {
                            Icon(Icons.Filled.Business, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (isMr) {
                                    "${activeBusiness.name} शॉर्टकट जोडा"
                                } else {
                                    "Pin '${activeBusiness.name}' Shortcut"
                                }
                            )
                        }
                    }

                    if (!pinSupported) {
                        Text(
                            text = if (isMr) {
                                "तुमच्या डिव्हाइस लाँचरने पिन शॉर्टकट अद्याप सपोर्ट केलेला नाही; अॅप आधीच अॅप ड्रॉवरमध्ये उपलब्ध आहे."
                            } else {
                                "Your current home launcher does not support programmatic shortcut pinning; BizGrow is already in your app drawer."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandAmber
                        )
                    }
                }
            }
        }

        // 3. Share App Install Link & Web/PWA Portal
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = null,
                            tint = BrandCyanAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isMr) "इतर डिव्हाइसवर इन्स्टॉल / शेअर करा" else "Install on Another Device & Share",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (isMr) {
                            "टीम सदस्यांसोबत अॅप लिंक शेअर करा किंवा डेस्कटॉप/मोबाइल ब्राउझरमध्ये उघडा."
                        } else {
                            "Share the BizGrow AI CRM workspace link with sales staff or launch it in browser for cross-device access."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = SHARED_APP_URL,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(SHARED_APP_URL))
                                onNotify(if (isMr) "अॅप लिंक कॉपी केली" else "App link copied to clipboard")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_app_install_link_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isMr) "लिंक कॉपी" else "Copy Link")
                        }
                        Button(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_SUBJECT,
                                        "BizGrow AI CRM - Install & Open Workspace"
                                    )
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "BizGrow AI CRM – All-in-One CRM, WhatsApp & Gemini AI Marketing Platform:\n$SHARED_APP_URL"
                                    )
                                }
                                context.startActivity(
                                    Intent.createChooser(
                                        shareIntent,
                                        if (isMr) "BizGrow AI CRM शेअर करा" else "Share BizGrow AI CRM"
                                    )
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_app_install_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isMr) "शेअर करा" else "Share App")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            try {
                                val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(SHARED_APP_URL))
                                context.startActivity(viewIntent)
                            } catch (e: Exception) {
                                onNotify(e.localizedMessage ?: "Unable to open browser")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_web_install_button")
                    ) {
                        Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isMr) "ब्राउझरमध्ये उघडा (Web / Desktop)" else "Open Web Workspace (Browser)")
                    }
                }
            }
        }

        // 4. APK Export & Team Installation Guide
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isMr) "APK डाउनलोड आणि टीम इन्स्टॉलेशन मार्गदर्शक" else "Android APK & Team Rollout Guide",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isMr) {
                            "१. AI Studio सेटिंग्ज मेन्यूमधून थेट Android APK किंवा AAB तयार व डाउनलोड करा.\n" +
                                "२. हातातल्या डिव्हाइसवर झटपट प्रवेशासाठी वरचा 'होम स्क्रीनवर जोडा' पर्याय वापरा.\n" +
                                "३. टीम सदस्यांनी त्यांच्या Google खात्याने साइन इन केल्यास डेटा सुरक्षित राहतो."
                        } else {
                            "1. Generate & download the signed Android APK / AAB directly from the AI Studio settings menu.\n" +
                                "2. Use 'Add BizGrow to Home Screen' above for instant 1-tap access on this device.\n" +
                                "3. Team members can sign in securely using Google Sign-In on their phones."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun pinBizGrowShortcut(
    context: Context,
    shortcutId: String,
    label: String,
    isMr: Boolean
): String {
    return try {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            return if (isMr) {
                "हे लाँचर होम स्क्रीन शॉर्टकट पिनिंगला सपोर्ट करत नाही."
            } else {
                "Your launcher does not support pinning shortcuts."
            }
        }
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val shortcut = ShortcutInfoCompat.Builder(context, shortcutId)
            .setShortLabel(label)
            .setLongLabel(label)
            .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(launchIntent)
            .build()
        val ok = ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
        if (ok) {
            if (isMr) "होम स्क्रीनवर '$label' शॉर्टकट विनंती पाठवली!" else "Pinned '$label' shortcut prompt opened!"
        } else {
            if (isMr) "शॉर्टकट जोडता आला नाही." else "Could not pin shortcut."
        }
    } catch (e: Exception) {
        e.localizedMessage ?: "Shortcut request failed"
    }
}
