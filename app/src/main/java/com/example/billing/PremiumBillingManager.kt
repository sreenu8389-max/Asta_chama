package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.example.data.PlayerPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SubscriptionPlanOption(
    val productId: String,
    val basePlanId: String = "",
    val offerToken: String?,
    val title: String,
    val billingPeriodLabel: String,
    val recurringPriceLabel: String,
    val hasFreeTrial: Boolean,
    val freeTrialLabel: String,
    val isPrepaid: Boolean = false,
    val isAvailableInStore: Boolean
) {
    val selectionKey: String
        get() = if (basePlanId.isNotBlank()) "$productId:$basePlanId" else productId
}

data class PremiumBillingState(
    val isConnected: Boolean = false,
    val isLoading: Boolean = false,
    val isPremiumActive: Boolean = isNewYearLaunchPromoActive(),
    val isPlaySubscriptionActive: Boolean = false,
    val isDiscountBypassActive: Boolean = false,
    val isLaunchPromoActive: Boolean = isNewYearLaunchPromoActive(),
    val appliedDiscountCode: String? = null,
    val activePlanId: String? = if (isNewYearLaunchPromoActive()) PLAN_ID_NEW_YEAR_LAUNCH_PROMO else null,
    val plans: List<SubscriptionPlanOption> = defaultPlaceholderPlans(),
    val statusMessage: String? = null,
    val discountErrorMessage: String? = null
) {
    companion object {
        const val PRODUCT_ID_MONTHLY = "asta_chamma_premium_monthly"
        const val PRODUCT_ID_YEARLY = "asta_chamma_premium_yearly"
        const val PLAN_ID_DISCOUNT_BYPASS = "discount_admin_free"
        const val PLAN_ID_NEW_YEAR_LAUNCH_PROMO = "promo_new_year_2027_free"
        const val ADMIN_DISCOUNT_CODE = "AdminFree"
        const val SUBSCRIPTION_MANAGEMENT_URL =
            "https://play.google.com/store/account/subscriptions?package=com.aistudio.jiggyboard.svsiwn"

        // 1-Month Free PRO Launch & New Year Offer: valid through Jan 31, 2027 23:59:59 UTC
        val NEW_YEAR_PROMO_END_EPOCH_MS: Long by lazy {
            java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                set(2027, java.util.Calendar.JANUARY, 31, 23, 59, 59)
                set(java.util.Calendar.MILLISECOND, 999)
            }.timeInMillis
        }

        fun isNewYearLaunchPromoActive(nowMs: Long = System.currentTimeMillis()): Boolean =
            nowMs <= NEW_YEAR_PROMO_END_EPOCH_MS

        fun isValidDiscountCode(rawCode: String?): Boolean {
            val normalized = rawCode?.trim().orEmpty()
            return normalized.equals(ADMIN_DISCOUNT_CODE, ignoreCase = true)
        }

        fun defaultPlaceholderPlans(): List<SubscriptionPlanOption> = listOf(
            SubscriptionPlanOption(
                productId = PRODUCT_ID_YEARLY,
                basePlanId = BASE_PLAN_YEARLY_AUTO,
                offerToken = null,
                title = "Yearly Premium (Best Value)",
                billingPeriodLabel = "per year",
                recurringPriceLabel = "Play Store pricing",
                hasFreeTrial = true,
                freeTrialLabel = "7-Day Free Trial",
                isPrepaid = false,
                isAvailableInStore = false
            ),
            SubscriptionPlanOption(
                productId = PRODUCT_ID_MONTHLY,
                basePlanId = BASE_PLAN_MONTHLY_AUTO,
                offerToken = null,
                title = "Monthly Premium",
                billingPeriodLabel = "per month",
                recurringPriceLabel = "Play Store pricing",
                hasFreeTrial = true,
                freeTrialLabel = "7-Day Free Trial",
                isPrepaid = false,
                isAvailableInStore = false
            )
        )

        const val BASE_PLAN_MONTHLY_AUTO = "1monthly-auto-renewal"
        const val BASE_PLAN_MONTHLY_PREPAID = "1premium-monthly"
        const val BASE_PLAN_YEARLY_AUTO = "2yearly-auto-renewal"
        const val BASE_PLAN_YEARLY_PREPAID = "2premium-yearly"

        fun findBestPlan(plans: List<SubscriptionPlanOption>, currentKey: String?): SubscriptionPlanOption? {
            if (currentKey != null) {
                plans.firstOrNull { it.selectionKey == currentKey }?.let { return it }
                plans.firstOrNull { it.productId == currentKey }?.let { return it }
            }
            return plans.firstOrNull { it.productId == PRODUCT_ID_YEARLY && !it.isPrepaid }
                ?: plans.firstOrNull { !it.isPrepaid && it.hasFreeTrial }
                ?: plans.firstOrNull()
        }
    }
}

/**
 * Manages real Google Play Billing subscriptions (`SUBS`) with 7-day free trial offer detection,
 * purchase acknowledgement, restore-purchases query, and DataStore entitlement caching.
 */
class PremiumBillingManager(
    context: Context,
    private val prefsRepository: PlayerPreferencesRepository
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(PremiumBillingState())
    val state: StateFlow<PremiumBillingState> = _state.asStateFlow()

    private var productDetailsMap: Map<String, ProductDetails> = emptyMap()

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    init {
        scope.launch {
            val cached = prefsRepository.preferencesFlow.first()
            val cachedBypassValid = cached.isDiscountBypassActive &&
                PremiumBillingState.isValidDiscountCode(cached.appliedDiscountCode)
            _state.update { cur ->
                val playActive = cur.isPlaySubscriptionActive || cached.isPlaySubscriptionActive
                val bypassActive = cur.isDiscountBypassActive || cachedBypassValid
                val promoActive = PremiumBillingState.isNewYearLaunchPromoActive()
                val resolvedCode = cur.appliedDiscountCode
                    ?: if (cachedBypassValid) cached.appliedDiscountCode else null
                cur.copy(
                    isPlaySubscriptionActive = playActive,
                    isDiscountBypassActive = bypassActive,
                    isLaunchPromoActive = promoActive,
                    appliedDiscountCode = resolvedCode,
                    isPremiumActive = playActive || bypassActive || promoActive,
                    activePlanId = when {
                        playActive -> cur.activePlanId ?: cached.premiumPlanId
                        bypassActive -> PremiumBillingState.PLAN_ID_DISCOUNT_BYPASS
                        promoActive -> PremiumBillingState.PLAN_ID_NEW_YEAR_LAUNCH_PROMO
                        else -> null
                    }
                )
            }
        }
        connect()
    }

    fun connect() {
        if (billingClient.isReady) {
            refreshAll()
            return
        }
        _state.update { it.copy(isLoading = true) }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    _state.update { it.copy(isConnected = true, isLoading = false, statusMessage = null) }
                    refreshAll()
                } else {
                    Log.w(TAG, "Play Billing setup unavailable: ${billingResult.debugMessage}")
                    _state.update {
                        it.copy(
                            isConnected = false,
                            isLoading = false,
                            statusMessage = "Google Play Billing is unavailable on this device."
                        )
                    }
                }
            }

            override fun onBillingServiceDisconnected() {
                _state.update { it.copy(isConnected = false) }
            }
        })
    }

    fun refreshAll() {
        if (!billingClient.isReady) {
            connect()
            return
        }
        querySubscriptionProducts()
        queryActivePurchases(userInitiatedRestore = false)
    }

    fun restorePurchases() {
        if (!billingClient.isReady) {
            connect()
            return
        }
        _state.update { it.copy(isLoading = true, statusMessage = "Checking Google Play subscriptions…") }
        queryActivePurchases(userInitiatedRestore = true)
    }

    fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null, discountErrorMessage = null) }
    }

    fun applyDiscountCode(rawCode: String): Boolean {
        val trimmed = rawCode.trim()
        if (trimmed.isEmpty()) {
            _state.update { it.copy(discountErrorMessage = "Please enter a discount code.") }
            return false
        }
        if (!PremiumBillingState.isValidDiscountCode(trimmed)) {
            _state.update {
                it.copy(discountErrorMessage = "Invalid discount code. Please check the code and try again.")
            }
            return false
        }
        val canonicalCode = PremiumBillingState.ADMIN_DISCOUNT_CODE
        _state.update { cur ->
            cur.copy(
                isDiscountBypassActive = true,
                appliedDiscountCode = canonicalCode,
                isPremiumActive = true,
                activePlanId = cur.activePlanId ?: PremiumBillingState.PLAN_ID_DISCOUNT_BYPASS,
                discountErrorMessage = null,
                statusMessage = "Discount code \"$canonicalCode\" applied! All Premium 3D packs, boards & ad-free play are unlocked."
            )
        }
        scope.launch {
            prefsRepository.savePremiumDiscountBypass(active = true, discountCode = canonicalCode)
        }
        return true
    }

    fun clearDiscountCode() {
        _state.update { cur ->
            val stillSubscribed = cur.isPlaySubscriptionActive
            val promoActive = PremiumBillingState.isNewYearLaunchPromoActive()
            cur.copy(
                isDiscountBypassActive = false,
                isLaunchPromoActive = promoActive,
                appliedDiscountCode = null,
                isPremiumActive = stillSubscribed || promoActive,
                activePlanId = when {
                    stillSubscribed -> cur.activePlanId?.takeUnless { it == PremiumBillingState.PLAN_ID_DISCOUNT_BYPASS }
                    promoActive -> PremiumBillingState.PLAN_ID_NEW_YEAR_LAUNCH_PROMO
                    else -> null
                },
                discountErrorMessage = null,
                statusMessage = when {
                    stillSubscribed -> "Discount pass removed. Your Google Play subscription remains active."
                    promoActive -> "Discount pass removed. Free New Year Launch PRO offer remains active until Jan 31, 2027."
                    else -> "Discount pass removed. Switched back to standard preview."
                }
            )
        }
        scope.launch {
            prefsRepository.savePremiumDiscountBypass(active = false, discountCode = null)
        }
    }

    private fun querySubscriptionProducts() {
        val products = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PremiumBillingState.PRODUCT_ID_MONTHLY)
                .setProductType(BillingClient.ProductType.SUBS)
                .build(),
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PremiumBillingState.PRODUCT_ID_YEARLY)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(products)
            .build()

        billingClient.queryProductDetailsAsync(params) { result, queryProductDetailsResult ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                Log.w(TAG, "queryProductDetails failed: ${result.debugMessage}")
                return@queryProductDetailsAsync
            }
            val unfetched = queryProductDetailsResult.unfetchedProductList
            if (unfetched.isNotEmpty()) {
                Log.w(
                    TAG,
                    "Unfetched billing products: " +
                        unfetched.joinToString { "${it.productId}(status=${it.statusCode})" }
                )
            }
            val detailsList = queryProductDetailsResult.productDetailsList
            productDetailsMap = detailsList.associateBy { it.productId }
            val resolvedPlans = listOf(
                PremiumBillingState.PRODUCT_ID_YEARLY,
                PremiumBillingState.PRODUCT_ID_MONTHLY
            ).flatMap { productId ->
                val details = productDetailsMap[productId]
                val isYearly = productId == PremiumBillingState.PRODUCT_ID_YEARLY
                if (details == null) {
                    listOf(
                        SubscriptionPlanOption(
                            productId = productId,
                            basePlanId = if (isYearly) {
                                PremiumBillingState.BASE_PLAN_YEARLY_AUTO
                            } else {
                                PremiumBillingState.BASE_PLAN_MONTHLY_AUTO
                            },
                            offerToken = null,
                            title = if (isYearly) "Yearly Premium (Best Value)" else "Monthly Premium",
                            billingPeriodLabel = if (isYearly) "per year" else "per month",
                            recurringPriceLabel = "Configure in Play Console",
                            hasFreeTrial = true,
                            freeTrialLabel = "7-Day Free Trial",
                            isPrepaid = false,
                            isAvailableInStore = false
                        )
                    )
                } else {
                    val groupedOffers = details.subscriptionOfferDetails.orEmpty()
                        .groupBy { it.basePlanId }

                    groupedOffers.map { (basePlanId, offersForBasePlan) ->
                        // Prefer an offer containing a free trial phase (priceAmountMicros == 0L)
                        val preferredOffer = offersForBasePlan.firstOrNull { offer ->
                            offer.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L }
                        } ?: offersForBasePlan.first()

                        val phases = preferredOffer.pricingPhases.pricingPhaseList
                        val trialPhase = phases.firstOrNull { it.priceAmountMicros == 0L }
                        val paidPhase = phases.lastOrNull { it.priceAmountMicros > 0L } ?: phases.lastOrNull()
                        val isPrepaid = paidPhase?.recurrenceMode == ProductDetails.RecurrenceMode.NON_RECURRING ||
                            basePlanId.contains("prepaid", ignoreCase = true)

                        val title = when {
                            isYearly && isPrepaid -> "1-Year Prepaid Pass"
                            isYearly -> "Yearly Premium (Best Value)"
                            isPrepaid -> "1-Month Prepaid Pass"
                            else -> "Monthly Premium"
                        }
                        val periodLabel = when {
                            isYearly && isPrepaid -> "for 1 year"
                            isYearly -> "per year"
                            isPrepaid -> "for 1 month"
                            else -> "per month"
                        }
                        val trialLabel = when {
                            isPrepaid -> "Prepaid"
                            trialPhase != null -> formatTrialPeriod(trialPhase.billingPeriod)
                            else -> "Auto-Renew"
                        }

                        SubscriptionPlanOption(
                            productId = productId,
                            basePlanId = basePlanId,
                            offerToken = preferredOffer.offerToken,
                            title = title,
                            billingPeriodLabel = periodLabel,
                            recurringPriceLabel = paidPhase?.formattedPrice ?: "Play Store pricing",
                            hasFreeTrial = !isPrepaid && trialPhase != null,
                            freeTrialLabel = trialLabel,
                            isPrepaid = isPrepaid,
                            isAvailableInStore = true
                        )
                    }
                }
            }.sortedWith(
                compareBy<SubscriptionPlanOption>(
                    { it.isPrepaid },
                    { it.productId != PremiumBillingState.PRODUCT_ID_YEARLY },
                    { !it.hasFreeTrial }
                )
            )
            _state.update { it.copy(plans = resolvedPlans, isLoading = false) }
        }
    }

    private fun formatTrialPeriod(isoPeriod: String): String = when (isoPeriod.uppercase()) {
        "P7D", "P1W" -> "7-Day Free Trial"
        "P14D", "P2W" -> "14-Day Free Trial"
        "P3D" -> "3-Day Free Trial"
        "P1M" -> "1-Month Free Trial"
        else -> "Free Trial Included"
    }

    fun launchSubscriptionPurchase(activity: Activity, planKeyOrProductId: String) {
        if (!billingClient.isReady) {
            connect()
            _state.update {
                it.copy(statusMessage = "Connecting to Google Play… Please tap Subscribe again in a moment.")
            }
            return
        }
        val plan = _state.value.plans.firstOrNull { it.selectionKey == planKeyOrProductId }
            ?: _state.value.plans.firstOrNull { it.productId == planKeyOrProductId }
        val resolvedProductId = plan?.productId ?: planKeyOrProductId
        val details = productDetailsMap[resolvedProductId]
        val offerToken = plan?.offerToken
        if (details == null || offerToken.isNullOrBlank()) {
            _state.update {
                it.copy(
                    statusMessage = "Subscription SKU ($resolvedProductId) is not yet available in Google Play Console. " +
                        "Make sure its base plan and offer are Active."
                )
            }
            return
        }

        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))
            .build()

        val launchResult = billingClient.launchBillingFlow(activity, flowParams)
        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.update {
                it.copy(statusMessage = "Unable to start Google Play checkout: ${launchResult.debugMessage}")
            }
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (purchases.isNullOrEmpty()) return
                handlePurchases(purchases, showFeedback = true)
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _state.update { it.copy(statusMessage = "Subscription checkout cancelled.") }
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                queryActivePurchases(userInitiatedRestore = true)
            }
            else -> {
                _state.update {
                    it.copy(statusMessage = "Google Play checkout error (${billingResult.responseCode}). Please try again.")
                }
            }
        }
    }

    private fun queryActivePurchases(userInitiatedRestore: Boolean) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                if (userInitiatedRestore) {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = "Could not verify subscriptions with Google Play."
                        )
                    }
                }
                return@queryPurchasesAsync
            }
            handlePurchases(purchases, showFeedback = userInitiatedRestore)
        }
    }

    private fun handlePurchases(purchases: List<Purchase>, showFeedback: Boolean) {
        val validSub = purchases.firstOrNull { purchase ->
            purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
                purchase.products.any {
                    it == PremiumBillingState.PRODUCT_ID_MONTHLY || it == PremiumBillingState.PRODUCT_ID_YEARLY
                }
        }

        if (validSub != null) {
            if (!validSub.isAcknowledged) {
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(validSub.purchaseToken)
                    .build()
                billingClient.acknowledgePurchase(ackParams) { ackResult ->
                    if (ackResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        applyEntitlement(
                            isActive = true,
                            planId = validSub.products.firstOrNull(),
                            message = if (showFeedback) "Asta Chamma Premium is active! Enjoy all 3D packs & ad-free play." else null
                        )
                    } else {
                        Log.w(TAG, "Acknowledge purchase failed: ${ackResult.debugMessage}")
                    }
                }
            } else {
                applyEntitlement(
                    isActive = true,
                    planId = validSub.products.firstOrNull(),
                    message = if (showFeedback) "Asta Chamma Premium is active!" else null
                )
            }
        } else {
            val hasPending = purchases.any { it.purchaseState == Purchase.PurchaseState.PENDING }
            applyEntitlement(
                isActive = false,
                planId = null,
                message = when {
                    hasPending -> "Your subscription payment is pending confirmation in Google Play."
                    showFeedback -> "No active Asta Chamma Premium subscription found on this Google account."
                    else -> null
                }
            )
        }
    }

    private fun applyEntitlement(isActive: Boolean, planId: String?, message: String?) {
        _state.update { cur ->
            val bypassActive = cur.isDiscountBypassActive
            val promoActive = PremiumBillingState.isNewYearLaunchPromoActive()
            val effectivePremium = isActive || bypassActive || promoActive
            val effectivePlanId = when {
                isActive -> planId
                bypassActive -> PremiumBillingState.PLAN_ID_DISCOUNT_BYPASS
                promoActive -> PremiumBillingState.PLAN_ID_NEW_YEAR_LAUNCH_PROMO
                else -> null
            }
            cur.copy(
                isLoading = false,
                isPlaySubscriptionActive = isActive,
                isLaunchPromoActive = promoActive,
                isPremiumActive = effectivePremium,
                activePlanId = effectivePlanId,
                statusMessage = message ?: cur.statusMessage
            )
        }
        scope.launch {
            prefsRepository.savePremiumSubscription(isActive, planId)
        }
    }

    fun release() {
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }

    companion object {
        private const val TAG = "PremiumBillingManager"
    }
}
