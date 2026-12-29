package com.evglukhov.twobrotherschess.ui.screens.board

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceInvitationTest {
    @Test fun laterKeepsBadgeUntilVoiceOpens() {
        val invite = VoiceInvitation()
        assertTrue(invite.banner)
        invite.later()
        assertFalse(invite.banner)
        assertTrue(invite.unread)
        invite.read()
        assertFalse(invite.unread)
        assertFalse(invite.joinRequested)
    }

    @Test fun openingVoiceDismissesBothIndicatorsWithoutJoining() {
        val invite = VoiceInvitation()
        invite.read()
        assertFalse(invite.banner)
        assertFalse(invite.unread)
        assertFalse(invite.joinRequested)
    }
}
