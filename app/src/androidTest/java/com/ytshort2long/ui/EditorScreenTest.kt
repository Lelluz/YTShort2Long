package com.ytshort2long.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ytshort2long.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditorScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun importActionAndLocalProcessingMessageAreVisible() {
        compose.onNodeWithText("YTShort2Long").assertIsDisplayed()
        compose.onNodeWithText("Importa video").assertIsDisplayed()
        compose.onNodeWithText("Elaborazione locale · Nessun caricamento online").performScrollTo().assertIsDisplayed()
    }
}
