package com.example.geargore

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TicketFlowComposeTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun createTicketAndAdvanceStatusFlow() {
        val uniqueTitle = "UI Тест Кабель ${System.currentTimeMillis() % 10000}"

        composeTestRule.onNodeWithContentDescription("Создать заявку").performClick()

        composeTestRule.onNodeWithText("Название *").performTextInput(uniqueTitle)
        composeTestRule.onNodeWithText("Кабинет *").performTextInput("404")
        composeTestRule.onNodeWithText("Описание *").performTextInput("Проверка работы через Compose UI Test")

        composeTestRule.onNodeWithText("Создать заявку (в статус «Новая»)").performScrollTo().performClick()

        composeTestRule.onNodeWithText("Поиск по названию или кабинету...").performTextInput(uniqueTitle)
        composeTestRule.onAllNodesWithText(uniqueTitle)
            .onLast()
            .assertIsDisplayed()
            .performClick()

        composeTestRule.onNodeWithText("Карточка заявки").assertIsDisplayed()
        composeTestRule.onNodeWithText("Перевести в статус «В работе»").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Перевести в статус «Выполнена»").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Заявка полностью выполнена. Редактирование и удаление заблокированы.").assertIsDisplayed()
    }
}
