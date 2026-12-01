package com.fsck.k9.activity.accounttabs

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import org.junit.Test

class AccountTabLabelFormatterTest {

    @Test
    fun `empty account list returns empty map`() {
        assertThat(AccountTabLabelFormatter.formatLabels(emptyList())).isEmpty()
    }

    @Test
    fun `known providers format to concise brand labels when no custom name`() {
        val accounts = listOf(
            source(uuid = "a1", customName = "1234567890@qq.com", email = "1234567890@qq.com"),
            source(uuid = "a2", customName = null, email = "alice@gmail.com"),
            source(uuid = "a3", customName = "", email = "hello@163.com"),
            source(uuid = "a4", customName = "me@outlook.com", email = "me@outlook.com"),
        )

        val labels = AccountTabLabelFormatter.formatLabels(accounts)

        assertThat(labels["a1"]).isEqualTo("QQ")
        assertThat(labels["a2"]).isEqualTo("Gmail")
        assertThat(labels["a3"]).isEqualTo("163")
        assertThat(labels["a4"]).isEqualTo("Outlook")
    }

    @Test
    fun `explicit custom name overrides domain short label`() {
        val accounts = listOf(
            source(uuid = "a1", customName = "公司主号", email = "work@gmail.com"),
            source(uuid = "a2", customName = "  Personal  ", email = "me@qq.com"),
        )

        val labels = AccountTabLabelFormatter.formatLabels(accounts)

        assertThat(labels["a1"]).isEqualTo("公司主号")
        assertThat(labels["a2"]).isEqualTo("Personal")
    }

    @Test
    fun `unknown domain uses capitalized primary domain segment`() {
        val accounts = listOf(
            source(uuid = "a1", customName = null, email = "alice@acme.io"),
            source(uuid = "a2", customName = null, email = "bob@mail.contoso.co.uk"),
        )

        val labels = AccountTabLabelFormatter.formatLabels(accounts)

        assertThat(labels["a1"]).isEqualTo("Acme")
        assertThat(labels["a2"]).isEqualTo("Contoso")
    }

    @Test
    fun `multiple accounts from same numeric provider disambiguate cleanly`() {
        val accounts = listOf(
            source(uuid = "a1", customName = null, email = "1234567890@qq.com"),
            source(uuid = "a2", customName = null, email = "8899112233@qq.com"),
        )

        val labels = AccountTabLabelFormatter.formatLabels(accounts)

        assertThat(labels["a1"]).isEqualTo("QQ·1234")
        assertThat(labels["a2"]).isEqualTo("QQ·8899")
    }

    @Test
    fun `multiple numeric accounts sharing prefix disambiguate using tail digits`() {
        val accounts = listOf(
            source(uuid = "a1", customName = null, email = "2504001111@qq.com"),
            source(uuid = "a2", customName = null, email = "2504002222@qq.com"),
        )

        val labels = AccountTabLabelFormatter.formatLabels(accounts)

        assertThat(labels["a1"]).isEqualTo("QQ·1111")
        assertThat(labels["a2"]).isEqualTo("QQ·2222")
    }

    @Test
    fun `multiple accounts from same text provider disambiguate by local part`() {
        val accounts = listOf(
            source(uuid = "a1", customName = null, email = "work@gmail.com"),
            source(uuid = "a2", customName = null, email = "home@gmail.com"),
        )

        val labels = AccountTabLabelFormatter.formatLabels(accounts)

        assertThat(labels["a1"]).isEqualTo("Gmail·work")
        assertThat(labels["a2"]).isEqualTo("Gmail·home")
    }

    @Test
    fun `identical local parts across alias domains fall back to full email`() {
        val accounts = listOf(
            source(uuid = "a1", customName = null, email = "alex@gmail.com"),
            source(uuid = "a2", customName = null, email = "alex@googlemail.com"),
        )

        val labels = AccountTabLabelFormatter.formatLabels(accounts)

        assertThat(labels.values.toList()).containsExactly("alex@gmail.com", "alex@googlemail.com")
    }

    @Test
    fun `identical emails across accounts append numeric suffix and blank uses fallback`() {
        val accounts = listOf(
            source(uuid = "a1", customName = null, email = "same@example.com"),
            source(uuid = "a2", customName = null, email = "same@example.com"),
            source(uuid = "a3", customName = null, email = ""),
        )

        val labels = AccountTabLabelFormatter.formatLabels(accounts, fallbackLabel = "邮箱")

        assertThat(labels["a1"]).isEqualTo("same@example.com")
        assertThat(labels["a2"]).isEqualTo("same@example.com (2)")
        assertThat(labels["a3"]).isEqualTo("邮箱")
    }

    private fun source(uuid: String, customName: String?, email: String): AccountTabSource {
        return AccountTabSource(
            uuid = uuid,
            customName = customName,
            email = email,
            chipColor = 0,
            unreadCount = 0,
        )
    }
}
