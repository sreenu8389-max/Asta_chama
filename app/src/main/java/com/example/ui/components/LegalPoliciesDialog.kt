package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.BrightGold
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.CarvedTeak
import com.example.ui.theme.CenterGoalGreen

enum class LegalPolicyTab {
    PRIVACY_POLICY,
    SUBSCRIPTION_TERMS
}

@Composable
fun LegalPoliciesDialog(
    initialTab: LegalPolicyTab = LegalPolicyTab.PRIVACY_POLICY,
    onManageSubscription: () -> Unit,
    onRequestDataDeletion: () -> Unit,
    onOpenWebPolicy: () -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 12.dp)
                .testTag("legal_policies_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            border = BorderStroke(1.5.dp, BurnishedGold.copy(alpha = 0.65f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF13221C),
                                    Color(0xFF1F362B),
                                    Color(0xFF2D2414)
                                )
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .testTag("legal_dialog_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close_dialog),
                            tint = Color(0xFFFFE5A3)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (activeTab == LegalPolicyTab.PRIVACY_POLICY) {
                                    Icons.Filled.PrivacyTip
                                } else {
                                    Icons.Filled.Gavel
                                },
                                contentDescription = null,
                                tint = BrightGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.legal_dialog_title),
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                        }
                        Text(
                            text = stringResource(R.string.legal_dialog_subtitle),
                            color = Color(0xFFD6E2DA),
                            fontSize = 11.5.sp
                        )
                    }
                }

                TabRow(
                    selectedTabIndex = activeTab.ordinal,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Tab(
                        selected = activeTab == LegalPolicyTab.PRIVACY_POLICY,
                        onClick = { activeTab = LegalPolicyTab.PRIVACY_POLICY },
                        text = {
                            Text(
                                text = stringResource(R.string.legal_tab_privacy),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                        },
                        modifier = Modifier.testTag("legal_tab_privacy")
                    )
                    Tab(
                        selected = activeTab == LegalPolicyTab.SUBSCRIPTION_TERMS,
                        onClick = { activeTab = LegalPolicyTab.SUBSCRIPTION_TERMS },
                        text = {
                            Text(
                                text = stringResource(R.string.legal_tab_terms),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                        },
                        modifier = Modifier.testTag("legal_tab_terms")
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 430.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (activeTab == LegalPolicyTab.PRIVACY_POLICY) {
                        PolicySectionBlock(
                            heading = "1. Developer & Contact",
                            body = "Asta Chamma is developed by Vikasit Bharat Technologies (123pdfworld.com). For privacy, billing, or support inquiries, contact ceo@123pdfworld.com."
                        )
                        PolicySectionBlock(
                            heading = "2. Data Collected & Purpose",
                            body = "• Local Play: No sign-in required. Preferences, themes, and local scores stay on your device.\n" +
                                "• Online Play (Optional Google Sign-In): Firebase Auth UID, Google display name, email address, online match statistics, friend lists, invite links, and active room state are stored securely in Google Cloud Firestore.\n" +
                                "• Optional Live Voice Chat: If you grant Microphone permission during online play, live audio is transmitted only within your active room and is not permanently archived.\n" +
                                "• Subscriptions (Google Play Billing): Only your subscription entitlement and product ID are synced to unlock Premium packs and remove ads. Payment card details are processed exclusively by Google Play.\n" +
                                "• Ads (Free Tier Only): Google AdMob uses the Android Advertising ID (AD_ID) and diagnostics to serve ads to free-tier users. Active Premium subscribers play ad-free."
                        )
                        PolicySectionBlock(
                            heading = "3. Security & Encryption",
                            body = "All data transmitted between Asta Chamma and Firebase, Google Play Billing, and AdMob is encrypted in transit over HTTPS/TLS. We never sell your personal data."
                        )
                        PolicySectionBlock(
                            heading = "4. Account & Data Deletion",
                            body = "You may request deletion of your online account, profile, friend list, and leaderboard records anytime by emailing ceo@123pdfworld.com from your Google account email. Deletion requests are completed within 7 business days."
                        )

                        OutlinedButton(
                            onClick = onRequestDataDeletion,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("legal_request_deletion_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteForever,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.legal_request_data_deletion),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        PolicySectionBlock(
                            heading = "1. Asta Chamma Premium Benefits",
                            body = "Asta Chamma Premium unlocks all interactive 3D coin packs (Trident Bull Rider, Shiva Linga Warrior, Super Guardians Pack, Turbo Mecha Cars), 3D themed boards (Mahishmati Temple 3D, Command Deck 3D, Cyber Speedway 3D), ad-free play, and early access to Hard Level (Pedda Asta Chamma)."
                        )
                        PolicySectionBlock(
                            heading = "2. 7-Day Free Trial & Billing",
                            body = "Eligible new subscribers start with a 7-day free trial. Unless canceled before the trial ends, your plan automatically converts into a recurring Monthly or Yearly paid subscription at the exact price displayed on your Google Play checkout screen."
                        )
                        PolicySectionBlock(
                            heading = "3. Auto-Renewal & Cancellation",
                            body = "Subscriptions renew automatically via Google Play unless canceled at least 24 hours before the end of the current trial or billing period. Your Google Play account is charged for renewal within 24 hours prior to period end.\n\n" +
                                "To cancel or switch plans anytime, open Google Play Store → Payments & subscriptions → Subscriptions → Asta Chamma. Uninstalling the app does not cancel an active subscription."
                        )
                        PolicySectionBlock(
                            heading = "4. Restore Purchases & Refunds",
                            body = "Switching devices or reinstalling? Tap \"Restore Purchases\" inside the Premium screen while signed into the same Google account. Refunds are governed by Google Play's Refund Policy."
                        )

                        Button(
                            onClick = onManageSubscription,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("legal_manage_subscription_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CenterGoalGreen,
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.premium_manage_subscription),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenWebPolicy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("legal_open_web_policy_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.legal_open_web_version),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("legal_close_cta_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BurnishedGold,
                                contentColor = CarvedTeak
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.hard_level_got_it),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PolicySectionBlock(
    heading: String,
    body: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = heading,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.5.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = body,
            fontSize = 12.sp,
            lineHeight = 17.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
