package net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.ui

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import net.thunderbird.components.core.logging.testing.TestLogger
import net.thunderbird.core.common.state.sideeffect.StateSideEffectHandler
import net.thunderbird.feature.mail.message.list.internal.fakes.RecordingSuspendFunction
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.BaseSideEffectHandlerTest
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.factories.OpenMessageSideEffectFactory
import net.thunderbird.feature.mail.message.list.ui.effect.MessageListEffect
import net.thunderbird.feature.mail.message.list.ui.event.MessageItemEvent
import net.thunderbird.feature.mail.message.list.ui.event.MessageListEvent
import net.thunderbird.feature.mail.message.list.ui.state.MessageListState

class OpenMessageSideEffectTest : BaseSideEffectHandlerTest() {

    @Test
    fun `handle() should return Consumed when event is OnMessageClick and newState is LoadedMessages`() = runTest {
        // Arrange
        val message = createMessageItemUi()
        val testSubject = createTestSubject()

        // Act
        val result = testSubject.handle(
            event = MessageItemEvent.OnMessageClick(message),
            oldState = createLoadedMessagesState(),
            newState = createLoadedMessagesState(activeMessage = message),
        )

        // Assert
        assertThat(result).isEqualTo(StateSideEffectHandler.ConsumeResult.Consumed)
    }

    @Test
    fun `handle() should return Ignored when event is OnMessageClick but newState is SelectingMessages`() = runTest {
        // Arrange
        val message = createMessageItemUi()
        val testSubject = createTestSubject()

        // Act
        val result = testSubject.handle(
            event = MessageItemEvent.OnMessageClick(message),
            oldState = createLoadedMessagesState(),
            newState = MessageListState.SelectingMessages(
                metadata = createReadyMetadata(),
                preferences = createMessageListPreferences(),
                messages = persistentListOf(),
            ),
        )

        // Assert
        assertThat(result).isEqualTo(StateSideEffectHandler.ConsumeResult.Ignored)
    }

    @Test
    fun `handle() should return Ignored when event is not OnMessageClick`() = runTest {
        // Arrange
        val testSubject = createTestSubject()

        // Act
        val result = testSubject.handle(
            event = MessageListEvent.EnterSelectionMode,
            oldState = createLoadedMessagesState(),
            newState = createLoadedMessagesState(),
        )

        // Assert
        assertThat(result).isEqualTo(StateSideEffectHandler.ConsumeResult.Ignored)
    }

    @Test
    fun `handle() should dispatch OpenMessage effect with active message`() = runTest {
        // Arrange
        val message = createMessageItemUi()
        val dispatchUiEffect = RecordingSuspendFunction<MessageListEffect>()
        val testSubject = createTestSubject(dispatchUiEffect = dispatchUiEffect.function)

        // Act
        testSubject.handle(
            event = MessageItemEvent.OnMessageClick(message),
            oldState = createLoadedMessagesState(),
            newState = createLoadedMessagesState(activeMessage = message),
        )

        // Assert
        assertThat(dispatchUiEffect.calls).containsExactly(MessageListEffect.OpenMessage(message = message))
    }

    @Test
    fun `handle() should throw when activeMessage is null`() = runTest {
        // Arrange
        val message = createMessageItemUi()
        val testSubject = createTestSubject()

        // Act & Assert
        assertFailure {
            testSubject.handle(
                event = MessageItemEvent.OnMessageClick(message),
                oldState = createLoadedMessagesState(),
                newState = createLoadedMessagesState(activeMessage = null),
            )
        }.isInstanceOf<IllegalArgumentException>()
    }

    @Test
    fun `Factory should create an OpenMessageSideEffect instance`() = runTest {
        // Arrange
        val factory = OpenMessageSideEffectFactory(logger = TestLogger())

        // Act
        val result = factory.create(scope = this, dispatch = {}, dispatchUiEffect = {})

        // Assert
        assertThat(result).isInstanceOf(OpenMessageSideEffect::class)
    }

    private fun createTestSubject(
        dispatch: suspend (MessageListEvent) -> Unit = {},
        dispatchUiEffect: suspend (MessageListEffect) -> Unit = {},
    ) = OpenMessageSideEffect(
        logger = TestLogger(),
        dispatch = dispatch,
        dispatchUiEffect = dispatchUiEffect,
    )
}
