package com.example

import com.example.audio.OnlineVoiceChatManager
import com.example.billing.PremiumBillingState
import com.example.billing.SubscriptionPlanOption
import com.example.engine.JiggyEngine
import com.example.model.BoardStyle
import com.example.model.CoinStyle
import com.example.model.GameLevel
import com.example.model.MatchMode
import com.example.model.OnlineMatchRoom
import com.example.model.PlayerId
import com.example.notifications.AppAnnouncement
import com.example.notifications.NotificationCategory
import com.example.notifications.buildNotificationFeed
import com.example.model.FriendInviteStatus
import com.example.model.FriendMatchInvite
import com.example.model.FriendRequestEntry
import com.example.model.FriendRequestStatus
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PremiumAndOnlineFeaturesTest {

    @Test
    fun clickableInviteUrl_containsHttpsAndQueryParams() {
        val url = OnlineMatchRoom.buildClickableInviteUrl(
            matchId = "match_abc123",
            inviteCode = "asta42"
        )
        assertEquals("https://123pdfworld.com/astachamma/join?code=ASTA42&match=match_abc123", url)

        val message = OnlineMatchRoom.buildShareInviteMessage(
            matchId = "match_abc123",
            inviteCode = "ASTA42",
            gameLevel = GameLevel.MEDIUM,
            matchMode = MatchMode.TWO_TEAMS
        )
        assertTrue(message.contains("https://123pdfworld.com/astachamma/join?code=ASTA42&match=match_abc123"))
        assertTrue(message.contains(OnlineMatchRoom.PLAY_STORE_URL))
    }

    @Test
    fun parseInviteLink_acceptsHttpsAndCustomScheme_andRejectsInvalidInput() {
        val httpsParsed = OnlineMatchRoom.parseInviteLink(
            scheme = "https",
            host = "123pdfworld.com",
            path = "/astachamma/join",
            matchQueryParam = "match_99",
            codeQueryParam = "ab12cd"
        )
        assertNotNull(httpsParsed)
        assertEquals("match_99", httpsParsed?.matchId)
        assertEquals("AB12CD", httpsParsed?.inviteCode)

        val legacyParsed = OnlineMatchRoom.parseInviteLink(
            scheme = "astachamma",
            host = "join",
            path = "/room_xyz",
            matchQueryParam = null,
            codeQueryParam = null
        )
        assertNotNull(legacyParsed)
        assertEquals("room_xyz", legacyParsed?.matchId)
        assertNull(legacyParsed?.inviteCode)

        // Untrusted host must be rejected
        val untrusted = OnlineMatchRoom.parseInviteLink(
            scheme = "https",
            host = "evil.example.com",
            path = "/astachamma/join",
            matchQueryParam = "match_99",
            codeQueryParam = "AB12CD"
        )
        assertNull(untrusted)

        // Path traversal / injection characters rejected
        val malformed = OnlineMatchRoom.parseInviteLink(
            scheme = "https",
            host = "123pdfworld.com",
            path = "/astachamma/join",
            matchQueryParam = "../bad/id",
            codeQueryParam = "!!"
        )
        assertNull(malformed)
    }

    @Test
    fun nextTurnPlayer_skipsAbandonedSeats_andResolvesTeammate() {
        // 4P: ONE -> THREE -> TWO -> FOUR -> ONE; if THREE abandoned, ONE -> TWO
        assertEquals(
            PlayerId.TWO,
            JiggyEngine.nextTurnPlayer(
                current = PlayerId.ONE,
                matchMode = MatchMode.FOUR_PLAYERS,
                abandonedSeats = setOf(PlayerId.THREE)
            )
        )

        // 2x2 Teams: P1 <-> P3 and P2 <-> P4
        assertEquals(PlayerId.THREE, JiggyEngine.teammateOf(PlayerId.ONE, MatchMode.TWO_TEAMS))
        assertEquals(PlayerId.ONE, JiggyEngine.teammateOf(PlayerId.THREE, MatchMode.TWO_TEAMS))
        assertEquals(PlayerId.FOUR, JiggyEngine.teammateOf(PlayerId.TWO, MatchMode.TWO_TEAMS))
        assertEquals(PlayerId.TWO, JiggyEngine.teammateOf(PlayerId.FOUR, MatchMode.TWO_TEAMS))
        assertNull(JiggyEngine.teammateOf(PlayerId.ONE, MatchMode.FOUR_PLAYERS))
    }

    @Test
    fun premiumGating_movesBullRiderAndNew3DPacksToPremium() {
        assertFalse(CoinStyle.LACQUERED_CROWN.isPremium)
        assertFalse(CoinStyle.FACETED_GEM.isPremium)
        assertFalse(CoinStyle.CARVED_WOOD_SHIELD.isPremium)

        assertTrue(CoinStyle.BULL_RIDER.isPremium)
        assertTrue(CoinStyle.SHIVA_WARRIOR.isPremium)
        assertTrue(CoinStyle.COSMIC_HEROES.isPremium)
        assertTrue(CoinStyle.MECHA_RACERS.isPremium)

        assertFalse(BoardStyle.GREEN_MARBLE_BRASS.isPremium)
        assertFalse(BoardStyle.CARVED_TEAK_IVORY.isPremium)
        assertFalse(BoardStyle.OBSIDIAN_GOLD.isPremium)

        assertTrue(BoardStyle.SACRED_WATERFALL_TEMPLE.isPremium)
        assertTrue(BoardStyle.COSMIC_HERO_ARENA.isPremium)
        assertTrue(BoardStyle.TURBO_MECHA_SPEEDWAY.isPremium)
    }

    @Test
    fun discountCode_adminFree_validatesCleanlyAndRejectsInvalidCodes() {
        assertTrue(PremiumBillingState.isValidDiscountCode("AdminFree"))
        assertTrue(PremiumBillingState.isValidDiscountCode("  AdminFree  "))
        assertTrue(PremiumBillingState.isValidDiscountCode("adminfree"))
        assertTrue(PremiumBillingState.isValidDiscountCode("ADMINFREE"))

        assertFalse(PremiumBillingState.isValidDiscountCode(null))
        assertFalse(PremiumBillingState.isValidDiscountCode(""))
        assertFalse(PremiumBillingState.isValidDiscountCode("   "))
        assertFalse(PremiumBillingState.isValidDiscountCode("AdminFree123"))
        assertFalse(PremiumBillingState.isValidDiscountCode("FREE"))
    }

    @Test
    fun subscriptionBasePlans_findBestPlanAndSelectionKeyWorkCorrectly() {
        val plans = listOf(
            SubscriptionPlanOption(
                productId = PremiumBillingState.PRODUCT_ID_YEARLY,
                basePlanId = PremiumBillingState.BASE_PLAN_YEARLY_AUTO,
                offerToken = "tok_y_auto",
                title = "Yearly Premium (Best Value)",
                billingPeriodLabel = "per year",
                recurringPriceLabel = "₹499",
                hasFreeTrial = true,
                freeTrialLabel = "7-Day Free Trial",
                isPrepaid = false,
                isAvailableInStore = true
            ),
            SubscriptionPlanOption(
                productId = PremiumBillingState.PRODUCT_ID_MONTHLY,
                basePlanId = PremiumBillingState.BASE_PLAN_MONTHLY_AUTO,
                offerToken = "tok_m_auto",
                title = "Monthly Premium",
                billingPeriodLabel = "per month",
                recurringPriceLabel = "₹49",
                hasFreeTrial = true,
                freeTrialLabel = "7-Day Free Trial",
                isPrepaid = false,
                isAvailableInStore = true
            ),
            SubscriptionPlanOption(
                productId = PremiumBillingState.PRODUCT_ID_YEARLY,
                basePlanId = PremiumBillingState.BASE_PLAN_YEARLY_PREPAID,
                offerToken = "tok_y_prepaid",
                title = "1-Year Prepaid Pass",
                billingPeriodLabel = "for 1 year",
                recurringPriceLabel = "₹499",
                hasFreeTrial = false,
                freeTrialLabel = "Prepaid",
                isPrepaid = true,
                isAvailableInStore = true
            )
        )

        val defaultBest = PremiumBillingState.findBestPlan(plans, null)
        assertEquals("asta_chamma_premium_yearly:2yearly-auto-renewal", defaultBest?.selectionKey)

        val prepaidSelected = PremiumBillingState.findBestPlan(
            plans,
            "asta_chamma_premium_yearly:2premium-yearly"
        )
        assertEquals("tok_y_prepaid", prepaidSelected?.offerToken)
        assertTrue(prepaidSelected?.isPrepaid == true)
    }

    @Test
    fun notificationCategory_fromRaw_parsesAliasesAndDefaultsToAnnouncements() {
        assertEquals(NotificationCategory.UPDATES, NotificationCategory.fromRaw("updates"))
        assertEquals(NotificationCategory.UPDATES, NotificationCategory.fromRaw("APP_UPDATE"))
        assertEquals(NotificationCategory.FRIEND_REQUESTS, NotificationCategory.fromRaw("friend_request"))
        assertEquals(NotificationCategory.CHALLENGES, NotificationCategory.fromRaw("REMATCH"))
        assertEquals(NotificationCategory.CHALLENGES, NotificationCategory.fromRaw("invite"))
        assertEquals(NotificationCategory.ANNOUNCEMENTS, NotificationCategory.fromRaw("promo"))
        assertEquals(NotificationCategory.ANNOUNCEMENTS, NotificationCategory.fromRaw(null))
        assertEquals(NotificationCategory.ANNOUNCEMENTS, NotificationCategory.fromRaw("unknown_type"))
    }

    @Test
    fun buildNotificationFeed_mergesPendingItems_filtersNonPending_sortsNewestAndTracksReadState() {
        val announcements = listOf(
            AppAnnouncement(
                id = "a1",
                title = "Season Update",
                body = "New 3D boards are live!",
                category = "UPDATES",
                actionUrl = "https://123pdfworld.com/astachamma/notes",
                createdAt = Timestamp(100, 0)
            ),
            AppAnnouncement(
                id = "a2",
                title = "Insecure link ignored",
                body = "Check details",
                category = "NEWS",
                actionUrl = "http://insecure.example.com",
                createdAt = Timestamp(50, 0)
            )
        )
        val invites = listOf(
            FriendMatchInvite(
                id = "i1",
                senderName = "Kiran",
                matchId = "match_1",
                inviteCode = "AB12CD",
                status = FriendInviteStatus.PENDING.name,
                createdAt = Timestamp(300, 0)
            ),
            FriendMatchInvite(
                id = "i_old",
                senderName = "Old",
                matchId = "match_old",
                inviteCode = "OLD123",
                status = FriendInviteStatus.DECLINED.name,
                createdAt = Timestamp(400, 0)
            )
        )
        val requests = listOf(
            FriendRequestEntry(
                id = "r1",
                senderName = "Priya",
                status = FriendRequestStatus.PENDING.name,
                createdAt = Timestamp(200, 0)
            ),
            FriendRequestEntry(
                id = "r_done",
                senderName = "Done",
                status = FriendRequestStatus.ACCEPTED.name,
                createdAt = Timestamp(500, 0)
            )
        )

        val feed = buildNotificationFeed(
            announcements = announcements,
            incomingInvites = invites,
            incomingFriendRequests = requests,
            readIds = setOf("friend_r1")
        )

        assertEquals(4, feed.size)
        assertEquals("challenge_i1", feed[0].id)
        assertEquals(NotificationCategory.CHALLENGES, feed[0].category)
        assertTrue(feed[0].isUnread)
        assertEquals("match_1", feed[0].deepLinkMatchId)

        assertEquals("friend_r1", feed[1].id)
        assertFalse(feed[1].isUnread)

        assertEquals("announcement_a1", feed[2].id)
        assertEquals(NotificationCategory.UPDATES, feed[2].category)
        assertEquals("https://123pdfworld.com/astachamma/notes", feed[2].actionUrl)

        assertEquals("announcement_a2", feed[3].id)
        assertNull(feed[3].actionUrl)
    }

    @Test
    fun voiceAudioHelpers_resampleAndCodecRoundTripCleanly() {
        val pcm16k = shortArrayOf(1000, 3000, -2000, -4000, 0, 0)
        val down8k = OnlineVoiceChatManager.downsample2xTo8k(pcm16k)
        assertEquals(3, down8k.size)
        assertEquals(2000.toShort(), down8k[0])
        assertEquals((-3000).toShort(), down8k[1])
        assertEquals(0.toShort(), down8k[2])

        val up16k = OnlineVoiceChatManager.upsample8kTo16k(shortArrayOf(1000, 3000))
        assertEquals(4, up16k.size)
        assertEquals(1000.toShort(), up16k[0])
        assertEquals(2000.toShort(), up16k[1])
        assertEquals(3000.toShort(), up16k[2])
        assertEquals(3000.toShort(), up16k[3])

        val encoded = OnlineVoiceChatManager.linearToMuLaw(4096)
        val decoded = OnlineVoiceChatManager.muLawToLinear(encoded)
        assertTrue(kotlin.math.abs(decoded - 4096) < 256)
    }
}
