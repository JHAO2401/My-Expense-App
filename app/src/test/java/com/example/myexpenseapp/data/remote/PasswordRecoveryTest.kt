package com.example.myexpenseapp.data.remote

import java.net.URLEncoder
import org.junit.Assert.*
import org.junit.Test

class PasswordRecoveryTest {
    private val project="https://project.supabase.co"
    private val proof="pkce_"+"a".repeat(64)
    private val link="$project/auth/v1/verify?token=$proof&type=recovery"
    @Test fun acceptsOnlyOwnProjectRecoveryProofIncludingGoogleMailWrapping() {
        assertEquals(proof,recoveryEmailToken(link,project))
        assertEquals(proof,recoveryEmailToken("https://www.google.com/url?q="+URLEncoder.encode(link,"UTF-8"),project))
        assertEquals(proof,recoveryEmailToken(link.replace("token=","token_hash="),project))
    }
    @Test fun unrelatedHostsAndVerificationTypesCannotChangeAnAccount() {
        listOf(link.replace("project.supabase.co","evil.test"),link.replace("https:","http:"),
            link.replace("type=recovery","type=signup"),link+"&type=recovery",
            link.replace("project.supabase.co","name@project.supabase.co"),link+"#token",
            link.replace("token=$proof","token=bad"),"https://evil.test/?url="+URLEncoder.encode(link,"UTF-8")).forEach {
            assertThrows(Exception::class.java) {recoveryEmailToken(it,project)}
        }
    }
}
