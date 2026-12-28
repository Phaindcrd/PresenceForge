package phaindcrd.presenceforge

import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.ConnectedDiscordUser
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.service.KeeperSnapshot
import phaindcrd.presenceforge.service.UserLookupState

class DiscordOAuthProtocolTest {

    @Test
    fun pkceS256ChallengeMatchesRfc7636TestVector() {
        // RFC 7636 Appendix B test vector
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val expectedChallenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        assertEquals(expectedChallenge, DiscordOAuthProtocol.computeS256Challenge(verifier))

        val generated = DiscordOAuthProtocol.generateCodeVerifier()
        assertTrue("Verifier length should be RFC 7636 compliant (43..128)", generated.length in 43..128)
        assertFalse(generated.contains("="))
        assertFalse(generated.contains("+"))
        assertFalse(generated.contains("/"))
    }

    @Test
    fun buildAuthorizeUrlContainsExpectedParamsForPresenceAndIdentifyScopes() {
        val presenceUrl = DiscordOAuthProtocol.buildAuthorizeUrl(
            appId = 123456789012345678L,
            state = "csrf_state_123",
            codeChallenge = "challenge_abc"
        )
        assertTrue(presenceUrl.startsWith("https://discord.com/oauth2/authorize?"))
        assertTrue(presenceUrl.contains("client_id=123456789012345678"))
        assertTrue(presenceUrl.contains("response_type=code"))
        assertTrue(presenceUrl.contains("sdk.social_layer_presence"))
        assertTrue(presenceUrl.contains("identify"))
        assertTrue(presenceUrl.contains("code_challenge=challenge_abc"))
        assertTrue(presenceUrl.contains("code_challenge_method=S256"))
        assertTrue(presenceUrl.contains("state=csrf_state_123"))
        assertTrue(presenceUrl.contains("redirect_uri=presenceforge%3A%2F%2Foauth%2Fcallback"))

        val profileOnlyUrl = DiscordOAuthProtocol.buildAuthorizeUrl(
            appId = 123456789012345678L,
            state = "csrf_state_456",
            codeChallenge = "challenge_def",
            includePresenceScope = false
        )
        assertTrue(profileOnlyUrl.contains("scope=identify"))
        assertFalse(profileOnlyUrl.contains("sdk.social_layer_presence"))

        assertTrue(DiscordOAuthProtocol.scopeIncludesPresence("identify openid sdk.social_layer_presence"))
        assertFalse(DiscordOAuthProtocol.scopeIncludesPresence("identify"))
        assertFalse(DiscordOAuthProtocol.scopeIncludesPresence(""))
    }

    @Test
    fun parseCallbackUrlHandlesAuthorizedDeniedAndUnrelatedUris() {
        val ok = DiscordOAuthProtocol.parseCallbackUrl("presenceforge://oauth/callback?code=abc123&state=st456")
        assertTrue(ok is OAuthCallbackParseResult.Authorized)
        ok as OAuthCallbackParseResult.Authorized
        assertEquals("abc123", ok.code)
        assertEquals("st456", ok.state)

        val denied = DiscordOAuthProtocol.parseCallbackUrl(
            "presenceforge://oauth/callback?error=access_denied&error_description=User+cancelled"
        )
        assertTrue(denied is OAuthCallbackParseResult.Error)
        denied as OAuthCallbackParseResult.Error
        assertEquals("access_denied", denied.error)
        assertEquals("User cancelled", denied.description)

        assertEquals(
            OAuthCallbackParseResult.Ignored,
            DiscordOAuthProtocol.parseCallbackUrl("https://discord.com/oauth/callback?code=x&state=y")
        )
        assertEquals(
            OAuthCallbackParseResult.Ignored,
            DiscordOAuthProtocol.parseCallbackUrl("presenceforge://other/path?code=x&state=y")
        )
    }

    @Test
    fun parseUserProfileJsonBuildsAnimatedStaticAndDefaultDiscordAvatarUrls() {
        val animatedJson = """
            {"id":"80351110224678912","username":"yachiyo","global_name":"Tsukimi Yachiyo","avatar":"a_8342729096ea3675442027381ff50dfe"}
        """.trimIndent()
        val animatedUser = DiscordOAuthProtocol.parseUserProfileJson(animatedJson)
        assertNotNull(animatedUser)
        assertEquals("Tsukimi Yachiyo", animatedUser!!.displayName)
        assertEquals("yachiyo", animatedUser.username)
        assertEquals("80351110224678912", animatedUser.userId)
        assertEquals(
            "https://cdn.discordapp.com/avatars/80351110224678912/a_8342729096ea3675442027381ff50dfe.gif?size=256",
            animatedUser.avatarUrl
        )

        val staticJson = """
            {"id":"80351110224678912","username":"kaguya","global_name":null,"avatar":"8342729096ea3675442027381ff50dfe"}
        """.trimIndent()
        val staticUser = DiscordOAuthProtocol.parseUserProfileJson(staticJson)
        assertNotNull(staticUser)
        assertEquals("kaguya", staticUser!!.displayName)
        assertEquals(
            "https://cdn.discordapp.com/avatars/80351110224678912/8342729096ea3675442027381ff50dfe.png?size=256",
            staticUser.avatarUrl
        )

        val defaultAvatarJson = """
            {"id":"80351110224678912","username":"noavatar","global_name":"No Avatar","avatar":null,"discriminator":"0"}
        """.trimIndent()
        val defaultUser = DiscordOAuthProtocol.parseUserProfileJson(defaultAvatarJson)
        assertNotNull(defaultUser)
        assertTrue(defaultUser!!.avatarUrl.startsWith("https://cdn.discordapp.com/embed/avatars/"))
        assertTrue(defaultUser.avatarUrl.endsWith(".png"))
    }

    @Test
    fun activePresenceStateResolverPrefersIpcUserAndFallsBackToVerifiedOAuthLinkedAccount() {
        val linked = ConnectedDiscordUser(
            displayName = "Linked User",
            username = "linked_u",
            userId = "123456789012345678",
            avatarUrl = "https://cdn.discordapp.com/embed/avatars/2.png"
        )
        val ipc = ConnectedDiscordUser(
            displayName = "IPC User",
            username = "ipc_u",
            userId = "987654321098765432",
            avatarUrl = "https://cdn.discordapp.com/embed/avatars/1.png"
        )

        // When LIVE with unavailable IPC user, verified OAuth linked account resolves as VERIFIED
        val liveNoIpc = KeeperSnapshot(
            status = KeeperPublishStatus.LIVE,
            connectedUser = null,
            userLookupState = UserLookupState.UNAVAILABLE
        )
        val resolvedLinked = ActivePresenceStateResolver.resolveAccountIdentity(liveNoIpc, linkedAccount = linked)
        assertEquals(AccountIdentityStatus.VERIFIED, resolvedLinked.status)
        assertEquals(linked, resolvedLinked.user)

        // When IPC user is available, IPC user takes priority
        val liveWithIpc = liveNoIpc.copy(connectedUser = ipc, userLookupState = UserLookupState.LOADED)
        val resolvedIpc = ActivePresenceStateResolver.resolveAccountIdentity(liveWithIpc, linkedAccount = linked)
        assertEquals(AccountIdentityStatus.VERIFIED, resolvedIpc.status)
        assertEquals(ipc, resolvedIpc.user)

        // When OFF and linked, LivePreview still gets verified user
        val offSnap = KeeperSnapshot(status = KeeperPublishStatus.OFF)
        val resolvedOffLinked = ActivePresenceStateResolver.resolveAccountIdentity(offSnap, linkedAccount = linked)
        assertEquals(AccountIdentityStatus.VERIFIED, resolvedOffLinked.status)
        assertEquals(linked, resolvedOffLinked.user)

        // When OFF and unlinked, stays DISCONNECTED
        val resolvedOffNone = ActivePresenceStateResolver.resolveAccountIdentity(offSnap, linkedAccount = null)
        assertEquals(AccountIdentityStatus.DISCONNECTED, resolvedOffNone.status)
    }
}
