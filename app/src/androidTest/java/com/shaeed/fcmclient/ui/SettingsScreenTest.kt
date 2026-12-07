package com.shaeed.fcmclient.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shaeed.fcmclient.myui.SettingsScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun topBar_displaysSettingsTitle() {
        composeTestRule.setContent {
            SettingsScreen(navController = rememberNavController())
        }
        composeTestRule.onNodeWithText("Settings", substring = true).assertIsDisplayed()
    }

    @Test
    fun fcmTokenSection_isDisplayed() {
        composeTestRule.setContent {
            SettingsScreen(navController = rememberNavController())
        }
        composeTestRule.onNodeWithText("FCM Token").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun copyTokenButton_isDisplayed() {
        composeTestRule.setContent {
            SettingsScreen(navController = rememberNavController())
        }
        composeTestRule.onNodeWithText("Copy Token").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun serverConfigSection_isDisplayed() {
        composeTestRule.setContent {
            SettingsScreen(navController = rememberNavController())
        }
        composeTestRule.onNodeWithText("Server Configuration").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun serverAddressField_isDisplayed() {
        composeTestRule.setContent {
            SettingsScreen(navController = rememberNavController())
        }
        composeTestRule.onNodeWithText("Server Address", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun sipUsernameField_isDisplayed() {
        composeTestRule.setContent {
            SettingsScreen(navController = rememberNavController())
        }
        composeTestRule.onNodeWithText("SIP username", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun saveAndConnectButton_isDisplayed() {
        composeTestRule.setContent {
            SettingsScreen(navController = rememberNavController())
        }
        composeTestRule.onNodeWithText("Save & Connect").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun restartSipSection_isDisplayed() {
        composeTestRule.setContent {
            SettingsScreen(navController = rememberNavController())
        }
        composeTestRule.onNodeWithText("Restart SIPConnect Server").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun restartButton_isDisplayed() {
        composeTestRule.setContent {
            SettingsScreen(navController = rememberNavController())
        }
        composeTestRule.onNodeWithText("Restart").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun voipClientSection_isDisplayed() {
        composeTestRule.setContent {
            SettingsScreen(navController = rememberNavController())
        }
        composeTestRule.onNodeWithText("VoIP Client").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun voipClientSection_listsBothClients() {
        composeTestRule.setContent {
            SettingsScreen(navController = rememberNavController())
        }
        composeTestRule.onNodeWithText("ZoIPer").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Linphone").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun voipClientSection_zoiperSelectedByDefault() {
        composeTestRule.setContent {
            SettingsScreen(navController = rememberNavController())
        }
        composeTestRule.onNodeWithText("ZoIPer").performScrollTo().assertIsSelected()
    }

    @Test
    fun voipClientSection_tappingLinphoneSelectsIt() {
        composeTestRule.setContent {
            SettingsScreen(navController = rememberNavController())
        }
        composeTestRule.onNodeWithText("Linphone").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Linphone").assertIsSelected()
        composeTestRule.onNodeWithText("ZoIPer").assertIsNotSelected()
    }
}
