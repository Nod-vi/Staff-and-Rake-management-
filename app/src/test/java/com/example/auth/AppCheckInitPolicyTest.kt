package com.example.auth

import org.junit.Assert.assertEquals
import org.junit.Test

class AppCheckInitPolicyTest {

  @Test
  fun debugBuildWithIntentToken_usesDebugProvider() {
    val choice = resolveAppCheckProviderChoice(
      isDebugBuild = true,
      intentDebugToken = "11111111-2222-3333-4444-555555555555",
      savedExplicitDebugToken = null,
      recaptchaSiteKey = "6LdSpSMuAAAAAOJMgxt0wcMZBchse2ORN8Qk6fux"
    )
    assertEquals(AppCheckProviderChoice.DEBUG_WITH_EXPLICIT_TOKEN, choice)
  }

  @Test
  fun debugBuildWithSavedExplicitHarnessToken_usesDebugProviderOnRelaunch() {
    val choice = resolveAppCheckProviderChoice(
      isDebugBuild = true,
      intentDebugToken = null,
      savedExplicitDebugToken = "11111111-2222-3333-4444-555555555555",
      recaptchaSiteKey = "6LdSpSMuAAAAAOJMgxt0wcMZBchse2ORN8Qk6fux"
    )
    assertEquals(AppCheckProviderChoice.DEBUG_WITH_EXPLICIT_TOKEN, choice)
  }

  @Test
  fun debugBuildOnPhysicalPhoneWithoutHarnessToken_usesRecaptchaEnterprise() {
    val choice = resolveAppCheckProviderChoice(
      isDebugBuild = true,
      intentDebugToken = null,
      savedExplicitDebugToken = null,
      recaptchaSiteKey = "6LdSpSMuAAAAAOJMgxt0wcMZBchse2ORN8Qk6fux"
    )
    assertEquals(AppCheckProviderChoice.RECAPTCHA_ENTERPRISE, choice)
  }

  @Test
  fun releaseBuildIgnoresDebugTokens_usesRecaptchaEnterprise() {
    val choice = resolveAppCheckProviderChoice(
      isDebugBuild = false,
      intentDebugToken = "11111111-2222-3333-4444-555555555555",
      savedExplicitDebugToken = "11111111-2222-3333-4444-555555555555",
      recaptchaSiteKey = "6LdSpSMuAAAAAOJMgxt0wcMZBchse2ORN8Qk6fux"
    )
    assertEquals(AppCheckProviderChoice.RECAPTCHA_ENTERPRISE, choice)
  }

  @Test
  fun debugBuildWithoutTokenOrRecaptchaKey_fallsBackToDebugProvider() {
    val choice = resolveAppCheckProviderChoice(
      isDebugBuild = true,
      intentDebugToken = null,
      savedExplicitDebugToken = null,
      recaptchaSiteKey = null
    )
    assertEquals(AppCheckProviderChoice.DEBUG_FALLBACK, choice)
  }
}
