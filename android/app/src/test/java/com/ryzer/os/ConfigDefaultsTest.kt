package com.ryzer.os

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigDefaultsTest {
    @Test fun newInstallSeesWizard() = assertTrue(SetupRules.needsWizard(configExisted = false, setupDone = false))
    @Test fun upgradeSkipsWizard() = assertFalse(SetupRules.needsWizard(configExisted = true, setupDone = true))
    @Test fun finishedWizardStaysDone() = assertFalse(SetupRules.needsWizard(configExisted = true, setupDone = true))
    @Test fun quitMidWizardShowsItAgain() = assertTrue(SetupRules.needsWizard(configExisted = true, setupDone = false))
}
