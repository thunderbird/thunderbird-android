package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import net.thunderbird.components.ui.testing.coroutines.MainDispatcherHelper
import net.thunderbird.feature.mail.message.composer.editor.ComposedBodyContent
import net.thunderbird.feature.mail.message.composer.editor.MessageBodyEditorMode
import net.thunderbird.feature.mail.message.composer.internal.domain.model.BlockType
import net.thunderbird.feature.mail.message.composer.internal.domain.model.InlineSpan
import net.thunderbird.feature.mail.message.composer.internal.domain.model.InlineStyle
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.Effect
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.Event
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.SurfaceMode

class HtmlMessageEditorViewModelTest {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val mainDispatcher = MainDispatcherHelper(UnconfinedTestDispatcher())

    @BeforeTest
    fun setUp() {
        mainDispatcher.setUp()
    }

    @AfterTest
    fun tearDown() {
        mainDispatcher.tearDown()
    }

    @Test
    fun `should add and remove style on selected range`() {
        // Arrange
        val testSubject = createTestSubject("Hello world")
        testSubject.select(start = 0, end = 5)

        // Act
        testSubject.event(Event.ToggleInlineStyle(InlineStyle.Bold))

        // Assert
        assertThat(testSubject.spans()).containsExactly(InlineSpan(0, 5, InlineStyle.Bold))
        assertThat(testSubject.state.value.activeInlineStyles).containsExactlyInAnyOrder(InlineStyle.Bold)

        // Act
        testSubject.event(Event.ToggleInlineStyle(InlineStyle.Bold))

        // Assert
        assertThat(testSubject.spans()).isEmpty()
    }

    @Test
    fun `should apply pending style to text typed at collapsed cursor`() {
        // Arrange
        val testSubject = createTestSubject()

        // Act
        testSubject.event(Event.ToggleInlineStyle(InlineStyle.Italic))

        // Assert
        assertThat(testSubject.state.value.pendingInlineStyles).containsExactlyInAnyOrder(InlineStyle.Italic)
        assertThat(testSubject.spans()).isEmpty()

        // Act
        testSubject.type("a")
        testSubject.type("ab")

        // Assert
        assertThat(testSubject.spans()).containsExactly(InlineSpan(0, 2, InlineStyle.Italic))
        assertThat(testSubject.state.value.pendingInlineStyles).isEmpty()
    }

    @Test
    fun `should stop inherited style when toggled off at cursor`() {
        // Arrange
        val testSubject = createTestSubject()
        testSubject.event(Event.ToggleInlineStyle(InlineStyle.Bold))
        testSubject.type("a")

        // Act
        testSubject.event(Event.ToggleInlineStyle(InlineStyle.Bold))
        testSubject.type("ab")

        // Assert
        assertThat(testSubject.spans()).containsExactly(InlineSpan(0, 1, InlineStyle.Bold))
    }

    @Test
    fun `should shift span when text is inserted before it`() {
        // Arrange
        val testSubject = createTestSubject("hello world")
        testSubject.select(start = 6, end = 11)
        testSubject.event(Event.ToggleInlineStyle(InlineStyle.Bold))
        testSubject.select(start = 0, end = 0)

        // Act
        testSubject.event(Event.BlockTextChanged(0, "my hello world", 3, 3))

        // Assert
        assertThat(testSubject.spans()).containsExactly(InlineSpan(9, 14, InlineStyle.Bold))
    }

    @Test
    fun `should toggle list and cycle heading levels`() {
        // Arrange
        val testSubject = createTestSubject("Title")

        // Act & Assert
        testSubject.event(Event.ToggleBlockType(BlockType.BulletListItem))
        assertThat(testSubject.state.value.activeBlockType).isEqualTo(BlockType.BulletListItem)
        testSubject.event(Event.ToggleBlockType(BlockType.BulletListItem))
        assertThat(testSubject.state.value.activeBlockType).isEqualTo(BlockType.Paragraph)

        val headingTypes = List(4) {
            testSubject.event(Event.ToggleBlockType(BlockType.Heading(1)))
            testSubject.state.value.activeBlockType
        }
        assertThat(headingTypes).containsExactly(
            BlockType.Heading(1),
            BlockType.Heading(2),
            BlockType.Heading(3),
            BlockType.Paragraph,
        )
    }

    @Test
    fun `should split block and request focus on enter`() = runTest {
        // Arrange
        val testSubject = createTestSubject("HelloWorld")

        testSubject.effect.test {
            // Act
            testSubject.event(Event.BlockTextChanged(0, "Hello\nWorld", 6, 6))

            // Assert
            assertThat(awaitItem()).isEqualTo(Effect.NotifyContentChanged(hasRichFormatting = false))
            assertThat(awaitItem()).isEqualTo(Effect.RequestFocus)
        }
        val state = testSubject.state.value
        assertThat(state.document.blocks.map { it.text }).containsExactly("Hello", "World")
        assertThat(state.activeBlockIndex).isEqualTo(1)
        assertThat(state.selectionStart).isEqualTo(0)
    }

    @Test
    fun `should leave list on enter in empty item`() {
        // Arrange
        val testSubject = createTestSubject()
        testSubject.event(Event.ToggleBlockType(BlockType.NumberedListItem))

        // Act
        testSubject.type("\n")

        // Assert
        val blocks = testSubject.state.value.document.blocks
        assertThat(blocks.map { it.type }).containsExactly(BlockType.Paragraph)
        assertThat(blocks.single().text).isEqualTo("")
    }

    @Test
    fun `should reset block type and then merge blocks on backspace at start`() {
        // Arrange
        val testSubject = createTestSubject("a\nb")
        testSubject.event(Event.BlockTextChanged(1, "b", 0, 0))
        testSubject.event(Event.ToggleBlockType(BlockType.Blockquote))

        // Act
        testSubject.event(Event.BackspaceAtStart(1))

        // Assert
        assertThat(testSubject.state.value.document.blocks.map { it.type })
            .containsExactly(BlockType.Paragraph, BlockType.Paragraph)

        // Act
        testSubject.event(Event.BackspaceAtStart(1))

        // Assert
        val state = testSubject.state.value
        assertThat(state.document.blocks.map { it.text }).containsExactly("ab")
        assertThat(state.activeBlockIndex).isEqualTo(0)
        assertThat(state.selectionStart).isEqualTo(1)
    }

    @Test
    fun `should reject unsafe link and accept https link`() {
        // Arrange
        val testSubject = createTestSubject("site")
        testSubject.select(start = 0, end = 4)
        testSubject.event(Event.OpenLinkDialog)

        // Act
        testSubject.event(Event.ConfirmLink("javascript:alert(1)"))

        // Assert
        assertThat(testSubject.state.value.linkDialogError).isTrue()
        assertThat(testSubject.state.value.showLinkDialog).isTrue()
        assertThat(testSubject.spans()).isEmpty()

        // Act
        testSubject.event(Event.ConfirmLink("https://thunderbird.net"))

        // Assert
        assertThat(testSubject.state.value.showLinkDialog).isFalse()
        assertThat(testSubject.spans())
            .containsExactly(InlineSpan(0, 4, InlineStyle.Link("https://thunderbird.net")))

        // Act
        testSubject.event(Event.RemoveLink)

        // Assert
        assertThat(testSubject.spans()).isEmpty()
    }

    @Test
    fun `should only accept allowed link schemes`() {
        assertThat(normalizeLinkUrl("thunderbird.net")).isEqualTo("https://thunderbird.net")
        assertThat(normalizeLinkUrl("example.org:8080/path")).isEqualTo("https://example.org:8080/path")
        assertThat(normalizeLinkUrl("http://example.org")).isEqualTo("http://example.org")
        assertThat(normalizeLinkUrl("mailto:user@example.org")).isEqualTo("mailto:user@example.org")
        assertThat(normalizeLinkUrl("tel:+15555550100")).isEqualTo("tel:+15555550100")
        assertThat(normalizeLinkUrl("data:text/html,x")).isNull()
        assertThat(normalizeLinkUrl("file:///etc/hosts")).isNull()
        assertThat(normalizeLinkUrl("https://")).isNull()
        assertThat(normalizeLinkUrl("not a link")).isNull()
    }

    @Test
    fun `should undo and redo typed word as one step`() {
        // Arrange
        val testSubject = createTestSubject()
        testSubject.type("a")
        testSubject.type("ab")
        testSubject.type("abc")

        // Act
        testSubject.event(Event.Undo)

        // Assert
        assertThat(testSubject.text()).isEqualTo("")
        assertThat(testSubject.state.value.canUndo).isFalse()
        assertThat(testSubject.state.value.canRedo).isTrue()

        // Act
        testSubject.event(Event.Redo)

        // Assert
        assertThat(testSubject.text()).isEqualTo("abc")
        assertThat(testSubject.state.value.canRedo).isFalse()
    }

    @Test
    fun `should switch between rich text and HTML source`() {
        // Arrange
        val testSubject = createTestSubject("Hi")

        // Act
        testSubject.event(Event.ToggleRawHtmlMode)

        // Assert
        assertThat(testSubject.state.value.surfaceMode).isEqualTo(SurfaceMode.RAW_HTML)
        assertThat(testSubject.state.value.rawHtmlText).isEqualTo("<p>Hi</p>")

        // Act
        testSubject.event(Event.ToggleRawHtmlMode)

        // Assert
        assertThat(testSubject.state.value.surfaceMode).isEqualTo(SurfaceMode.WYSIWYG)
        assertThat(testSubject.text()).isEqualTo("Hi")
    }

    @Test
    fun `should ask before simplifying complex HTML`() {
        // Arrange
        val testSubject = createTestSubject()
        val html = "<table><tr><td>cell</td></tr></table>"
        testSubject.event(Event.ToggleRawHtmlMode)
        testSubject.event(Event.RawHtmlChanged(html, 0))

        // Act
        testSubject.event(Event.ToggleRawHtmlMode)

        // Assert
        assertThat(testSubject.state.value.showSimplifyHtmlWarningDialog).isTrue()
        assertThat(testSubject.state.value.surfaceMode).isEqualTo(SurfaceMode.RAW_HTML)

        // Act
        testSubject.event(Event.CancelSimplifyComplexHtml)

        // Assert
        assertThat(testSubject.state.value.showSimplifyHtmlWarningDialog).isFalse()
        assertThat(testSubject.state.value.rawHtmlText).isEqualTo(html)

        // Act
        testSubject.event(Event.ToggleRawHtmlMode)
        testSubject.event(Event.ConfirmSimplifyComplexHtml)

        // Assert
        assertThat(testSubject.state.value.surfaceMode).isEqualTo(SurfaceMode.WYSIWYG)
        assertThat(testSubject.text()).isEqualTo("cell")

        // Act
        testSubject.event(Event.Undo)

        // Assert
        assertThat(testSubject.state.value.rawHtmlText).isEqualTo(html)
    }

    @Test
    fun `should keep complex HTML content in source surface`() {
        // Arrange
        val testSubject = createTestSubject()

        // Act
        testSubject.event(Event.SetHtmlContent("<table></table>"))

        // Assert
        assertThat(testSubject.state.value.surfaceMode).isEqualTo(SurfaceMode.RAW_HTML)
        assertThat(testSubject.state.value.containsComplexRawHtml).isTrue()
    }

    @Test
    fun `should not allow formatting when locked to plain text`() {
        // Arrange
        val testSubject = createTestSubject()
        testSubject.event(Event.SetEditorMode(MessageBodyEditorMode.PLAIN_TEXT_LOCKED))
        testSubject.event(Event.SetPlainText("one\ntwo"))
        testSubject.select(start = 0, end = 3, text = "one\ntwo")

        // Act
        testSubject.event(Event.ToggleInlineStyle(InlineStyle.Bold))
        testSubject.event(Event.ToggleBlockType(BlockType.BulletListItem))
        testSubject.event(Event.ToggleRawHtmlMode)

        // Assert
        assertThat(testSubject.state.value.surfaceMode).isEqualTo(SurfaceMode.WYSIWYG)
        assertThat(testSubject.currentComposedBodyContent()).isEqualTo(
            ComposedBodyContent(
                plainText = "one\ntwo",
                htmlFragment = null,
                hasRichFormatting = false,
                cursorPosition = 0,
            ),
        )
    }

    @Test
    fun `should compose rich text body with cursor position across blocks`() {
        // Arrange
        val testSubject = createTestSubject("one\ntwo")

        // Act
        testSubject.event(Event.SetCursorPosition(5))
        val result = testSubject.currentComposedBodyContent()

        // Assert
        assertThat(result).isEqualTo(
            ComposedBodyContent(
                plainText = "one\ntwo",
                htmlFragment = "<p>one</p><p>two</p>",
                hasRichFormatting = false,
                cursorPosition = 5,
            ),
        )
    }

    @Test
    fun `should sanitize HTML source when composing body`() {
        // Arrange
        val testSubject = createTestSubject()
        testSubject.event(Event.ToggleRawHtmlMode)
        testSubject.event(Event.RawHtmlChanged("<p>Hi</p><script>x()</script>", 0))

        // Act
        val result = testSubject.currentComposedBodyContent()

        // Assert
        assertThat(result).isEqualTo(
            ComposedBodyContent(
                plainText = "Hi",
                htmlFragment = "<p>Hi</p>",
                hasRichFormatting = true,
                cursorPosition = 0,
            ),
        )
    }

    @Test
    fun `should preserve rich formatting and undo history across temporary plain text lock`() {
        // Arrange
        val testSubject = createTestSubject("Item")
        testSubject.select(start = 0, end = 4)
        testSubject.event(Event.ToggleInlineStyle(InlineStyle.Bold))
        testSubject.event(Event.ToggleBlockType(BlockType.BulletListItem))

        // Act
        testSubject.event(Event.SetEditorMode(MessageBodyEditorMode.PLAIN_TEXT_LOCKED))
        assertThat(testSubject.currentComposedBodyContent().htmlFragment).isNull()
        assertThat(testSubject.state.value.canUndo).isTrue()

        testSubject.event(Event.SetEditorMode(MessageBodyEditorMode.RICH_HTML_AVAILABLE))

        // Assert
        assertThat(testSubject.state.value.activeBlockType).isEqualTo(BlockType.BulletListItem)
        assertThat(testSubject.spans()).containsExactly(InlineSpan(0, 4, InlineStyle.Bold))
        assertThat(testSubject.state.value.canUndo).isTrue()
    }

    @Test
    fun `should preserve selection range in raw HTML mode`() {
        // Arrange
        val testSubject = createTestSubject()
        testSubject.event(Event.ToggleRawHtmlMode)

        // Act
        testSubject.event(
            Event.RawHtmlChanged(
                html = "<p>Hello world</p>",
                selectionStart = 3,
                selectionEnd = 8,
            ),
        )

        // Assert
        assertThat(testSubject.state.value.selectionStart).isEqualTo(3)
        assertThat(testSubject.state.value.selectionEnd).isEqualTo(8)
    }

    private fun createTestSubject(text: String = "") = HtmlMessageEditorViewModel(
        codec = FakeHtmlEditorDocumentCodec(),
        sanitizer = FakeHtmlMessageBodySanitizer(),
    ).apply {
        if (text.isNotEmpty()) event(Event.SetPlainText(text))
    }

    private fun HtmlMessageEditorViewModel.type(text: String) {
        event(Event.BlockTextChanged(0, text, text.length, text.length))
    }

    private fun HtmlMessageEditorViewModel.select(start: Int, end: Int, text: String = text()) {
        event(Event.BlockTextChanged(0, text, start, end))
    }

    private fun HtmlMessageEditorViewModel.text() = state.value.document.blocks.first().text

    private fun HtmlMessageEditorViewModel.spans() = state.value.document.blocks.first().spans
}
