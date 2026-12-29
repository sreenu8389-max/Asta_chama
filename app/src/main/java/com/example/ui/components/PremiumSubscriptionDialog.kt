package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.billing.PremiumBillingState
import com.example.billing.SubscriptionPlanOption
import com.example.ui.theme.BrightGold
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.CarvedTeak
import com.example.ui.theme.CenterGoalGreen

@Composable
fun PremiumSubscriptionDialog(
    billingState: PremiumBillingState,
    onSubscribe: (productId: String) -> Unit,
    onRestorePurchases: () -> Unit,
    onManageSubscription: () -> Unit,
    onApplyDiscountCode: (String) -> Unit,
    onClearDiscountCode: () -> Unit,
    onOpenLegalPolicy: (LegalPolicyTab) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedPlanKey by remember {
        mutableStateOf(
            PremiumBillingState.findBestPlan(billingState.plans, null)?.selectionKey
                ?: PremiumBillingState.PRODUCT_ID_YEARLY
        )
    }
    var discountCodeInput by remember { mutableStateOf("") }
    val selectedPlan = PremiumBillingState.findBestPlan(billingState.plans, selectedPlanKey)
    val effectiveSelectedKey = selectedPlan?.selectionKey ?: selectedPlanKey

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 12.dp)
                .testTag("premium_subscription_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            border = BorderStroke(1.5.dp, BurnishedGold.copy(alpha = 0.7f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Royal Gold Header Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF1A1208),
                                    Color(0xFF3E290F),
                                    Color(0xFF1D2B24)
                                )
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .testTag("premium_dialog_close_button")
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
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = BrightGold.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WorkspacePremium,
                                    contentDescription = null,
                                    tint = BrightGold,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = when {
                                        billingState.isDiscountBypassActive && !billingState.isPlaySubscriptionActive ->
                                            stringResource(R.string.premium_discount_active_badge)
                                        billingState.isLaunchPromoActive && !billingState.isPlaySubscriptionActive ->
                                            stringResource(R.string.promo_new_year_badge)
                                        billingState.isPremiumActive ->
                                            stringResource(R.string.premium_badge_active)
                                        else ->
                                            stringResource(R.string.premium_badge_trial)
                                    },
                                    color = BrightGold,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.premium_title),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp
                        )
                        Text(
                            text = stringResource(R.string.premium_subtitle),
                            color = Color(0xFFE7D8BC),
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Included Premium Highlights
                    PremiumPerkRow(
                        icon = Icons.Filled.AutoAwesome,
                        title = "Trident Bull Rider & Shiva Linga Warrior",
                        detail = "Animated charging bull with swinging Shivlinga mala + mythic warrior hoisting the sacred Shiva Linga"
                    )
                    PremiumPerkRow(
                        icon = Icons.Filled.Shield,
                        title = "Super Guardians 3D Hero Pack",
                        detail = "4 distinct 3D heroes per seat: Tech Armor, Star-Shield Captain, Thunder Hammer & Power Titan"
                    )
                    PremiumPerkRow(
                        icon = Icons.Filled.DirectionsCar,
                        title = "Turbo Mecha Cars Pack",
                        detail = "3D supercars with spinning wheels & nitro flames that morph into Mecha-Bots on an 8-jump!"
                    )
                    PremiumPerkRow(
                        icon = Icons.Filled.Star,
                        title = "3 Interactive 3D Boards + Hard Level + Ad-Free",
                        detail = "Mahishmati Temple 3D, Command Deck 3D, Cyber Speedway 3D, zero ads & Pedda Asta Chamma access"
                    )
                    PremiumPerkRow(
                        icon = Icons.Filled.WorkspacePremium,
                        title = "Live Voice Chat & In-Match Text Messages",
                        detail = "Echo-cancelled live voice chat and instant text messages with opponents in online matches"
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    if (billingState.isPremiumActive) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = CenterGoalGreen.copy(alpha = 0.14f),
                            border = BorderStroke(1.2.dp, CenterGoalGreen.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = CenterGoalGreen,
                                    modifier = Modifier.size(26.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when {
                                            billingState.isDiscountBypassActive && !billingState.isPlaySubscriptionActive ->
                                                stringResource(R.string.premium_discount_active_title)
                                            billingState.isLaunchPromoActive && !billingState.isPlaySubscriptionActive ->
                                                stringResource(R.string.promo_new_year_title)
                                            else ->
                                                "Asta Chamma Premium Active"
                                        },
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = when {
                                            billingState.isDiscountBypassActive && !billingState.isPlaySubscriptionActive ->
                                                stringResource(
                                                    R.string.premium_discount_active_subtitle,
                                                    billingState.appliedDiscountCode ?: PremiumBillingState.ADMIN_DISCOUNT_CODE
                                                )
                                            billingState.isLaunchPromoActive && !billingState.isPlaySubscriptionActive ->
                                                stringResource(R.string.promo_new_year_subtitle)
                                            else ->
                                                "All 3D coin packs, themed boards, and ad-free play are unlocked."
                                        },
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (billingState.isPlaySubscriptionActive) {
                            OutlinedButton(
                                onClick = onManageSubscription,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("manage_subscription_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.premium_manage_subscription),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (billingState.isDiscountBypassActive) {
                            OutlinedButton(
                                onClick = onClearDiscountCode,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("remove_discount_code_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.premium_discount_remove_cta),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { onOpenLegalPolicy(LegalPolicyTab.PRIVACY_POLICY) },
                                modifier = Modifier.testTag("premium_active_privacy_link")
                            ) {
                                Text(
                                    text = stringResource(R.string.legal_tab_privacy),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "•",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { onOpenLegalPolicy(LegalPolicyTab.SUBSCRIPTION_TERMS) },
                                modifier = Modifier.testTag("premium_active_terms_link")
                            ) {
                                Text(
                                    text = stringResource(R.string.legal_tab_terms),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    } else {
                        // Plan Selector Cards
                        billingState.plans.forEach { plan ->
                            SubscriptionPlanCard(
                                plan = plan,
                                isSelected = plan.selectionKey == effectiveSelectedKey,
                                onSelect = { selectedPlanKey = plan.selectionKey }
                            )
                        }

                        billingState.statusMessage?.let { msg ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = msg,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = { onSubscribe(effectiveSelectedKey) },
                            enabled = !billingState.isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("start_free_trial_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BurnishedGold,
                                contentColor = CarvedTeak
                            )
                        ) {
                            if (billingState.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = CarvedTeak
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = when {
                                    selectedPlan?.isPrepaid == true ->
                                        stringResource(R.string.premium_buy_prepaid_cta)
                                    selectedPlan?.hasFreeTrial == true ->
                                        stringResource(R.string.premium_start_trial_cta)
                                    else ->
                                        stringResource(R.string.premium_subscribe_now_cta)
                                },
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = onRestorePurchases,
                                modifier = Modifier.testTag("restore_purchases_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.premium_restore_purchases),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("premium_not_now_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.premium_not_now),
                                    fontSize = 12.sp
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 2.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )

                        // Preview, Admin & Tester Discount Code Bypass
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ConfirmationNumber,
                                        contentDescription = null,
                                        tint = BurnishedGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.premium_discount_section_title),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = discountCodeInput,
                                        onValueChange = { discountCodeInput = it },
                                        placeholder = {
                                            Text(
                                                text = stringResource(R.string.premium_discount_input_label),
                                                fontSize = 13.sp
                                            )
                                        },
                                        singleLine = true,
                                        isError = billingState.discountErrorMessage != null,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(
                                            onDone = { onApplyDiscountCode(discountCodeInput) }
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("discount_code_input")
                                    )
                                    Button(
                                        onClick = { onApplyDiscountCode(discountCodeInput) },
                                        modifier = Modifier
                                            .height(52.dp)
                                            .testTag("apply_discount_code_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CenterGoalGreen,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Text(
                                            text = stringResource(R.string.premium_discount_apply_cta),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                billingState.discountErrorMessage?.let { err ->
                                    Text(
                                        text = err,
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.testTag("discount_code_error")
                                    )
                                }
                            }
                        }

                        Text(
                            text = when {
                                selectedPlan?.isPrepaid == true -> stringResource(
                                    R.string.premium_prepaid_terms_note,
                                    selectedPlan.recurringPriceLabel,
                                    selectedPlan.billingPeriodLabel
                                )
                                selectedPlan?.hasFreeTrial == false -> stringResource(
                                    R.string.premium_auto_renew_no_trial_note,
                                    selectedPlan.recurringPriceLabel,
                                    selectedPlan.billingPeriodLabel
                                )
                                else -> stringResource(
                                    R.string.premium_trial_terms_note,
                                    selectedPlan?.recurringPriceLabel ?: "Play Store pricing",
                                    selectedPlan?.billingPeriodLabel ?: "per period"
                                )
                            },
                            fontSize = 11.sp,
                            lineHeight = 15.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("premium_renewal_disclosure")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { onOpenLegalPolicy(LegalPolicyTab.PRIVACY_POLICY) },
                                modifier = Modifier.testTag("premium_privacy_policy_link")
                            ) {
                                Text(
                                    text = stringResource(R.string.legal_tab_privacy),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "•",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { onOpenLegalPolicy(LegalPolicyTab.SUBSCRIPTION_TERMS) },
                                modifier = Modifier.testTag("premium_subscription_terms_link")
                            ) {
                                Text(
                                    text = stringResource(R.string.legal_tab_terms),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PremiumPerkRow(
    icon: ImageVector,
    title: String,
    detail: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(BurnishedGold.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = BurnishedGold,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = detail,
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SubscriptionPlanCard(
    plan: SubscriptionPlanOption,
    isSelected: Boolean,
    onSelect: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onSelect)
            .testTag("subscription_plan_${plan.selectionKey}"),
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) {
            BurnishedGold.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) BurnishedGold else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = plan.title,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (plan.hasFreeTrial || plan.isPrepaid) {
                        val badgeColor = if (plan.isPrepaid) BurnishedGold else CenterGoalGreen
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeColor.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = plan.freeTrialLabel,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                color = badgeColor,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
                Text(
                    text = when {
                        plan.isPrepaid -> "${plan.recurringPriceLabel} ${plan.billingPeriodLabel} • No auto-renewal"
                        plan.hasFreeTrial -> "Then ${plan.recurringPriceLabel} ${plan.billingPeriodLabel}"
                        else -> "${plan.recurringPriceLabel} ${plan.billingPeriodLabel} • Auto-renewing"
                    },
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .border(
                        width = 2.dp,
                        color = if (isSelected) BurnishedGold else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    )
                    .background(if (isSelected) BurnishedGold else Color.Transparent),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(CarvedTeak)
                    )
                }
            }
        }
    }
}

@Composable
fun HardLevelComingSoonDialog(
    isPremiumSubscribed: Boolean,
    onOpenPremium: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hard_level_coming_soon_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            border = BorderStroke(1.5.dp, BurnishedGold.copy(alpha = 0.7f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(BrightGold.copy(alpha = 0.35f), BurnishedGold.copy(alpha = 0.12f))
                            )
                        )
                        .border(1.5.dp, BurnishedGold, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPremiumSubscribed) Icons.Filled.WorkspacePremium else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = BurnishedGold,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = BurnishedGold.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = stringResource(R.string.hard_level_badge),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = BurnishedGold
                    )
                }

                Text(
                    text = stringResource(R.string.hard_level_title),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 19.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = stringResource(R.string.hard_level_coming_soon_body),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!isPremiumSubscribed) {
                    Button(
                        onClick = {
                            onDismiss()
                            onOpenPremium()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("hard_level_try_premium_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BurnishedGold,
                            contentColor = CarvedTeak
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WorkspacePremium,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.premium_start_trial_cta),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                }

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("hard_level_close_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.hard_level_got_it),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
