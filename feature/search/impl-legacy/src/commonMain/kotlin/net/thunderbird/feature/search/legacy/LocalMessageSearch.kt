package net.thunderbird.feature.search.legacy

import kotlinx.serialization.Serializable
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.UnifiedAccountId
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderRole
import net.thunderbird.feature.mail.message.ThreadId
import net.thunderbird.feature.search.legacy.api.MessageSearchField
import net.thunderbird.feature.search.legacy.api.MessageSearchSpecification
import net.thunderbird.feature.search.legacy.api.SearchAttribute
import net.thunderbird.feature.search.legacy.api.SearchCondition

/**
 * This class represents a local search.
 *
 * Removing conditions could be done through matching there unique id in the leafset and then
 * removing them from the tree.
 *
 * TODO implement a complete addAllowedFolder method
 * TODO conflicting conditions check on add
 * TODO duplicate condition checking?
 * TODO assign each node a unique id that's used to retrieve it from the leafset and remove.
 */
@Serializable
@Suppress("TooManyFunctions")
class LocalMessageSearch : MessageSearchSpecification {
    var id: AccountId? = null

    @Serializable(with = LocalMessageSearchTypeSerializer::class)
    var type: LocalMessageSearchType = LocalMessageSearchType.Account
    var isManualSearch: Boolean = false

    // since the uuid isn't in the message table it's not in the tree neither
    private val accountIdSet: MutableSet<AccountId> = HashSet()
    private var conditionsRoot: SearchConditionTreeNode? = null

    /**
     * Gets the leafset of the related condition tree.
     *
     * @return All the leaf conditions as a set.
     */
    var leafSet: MutableSet<SearchConditionTreeNode> = HashSet()
        private set

    /**
     * Add a new account to the search. When no accounts are
     * added manually we search all accounts on the device.
     *
     * @param accountId [AccountId] of the account to be added.
     */
    fun addAccountId(accountId: AccountId) {
        accountIdSet.add(accountId)
    }

    /**
     * Adds the provided node as the second argument of an AND
     * clause to this node.
     *
     * @param field Message table field to match against.
     * @param value Value to look for.
     * @param attribute Attribute to use when matching.
     */
    fun and(field: MessageSearchField, value: String, attribute: SearchAttribute) {
        and(SearchCondition(field, attribute, value))
    }

    /**
     * Adds the provided condition as the second argument of an AND
     * clause to this node.
     *
     * @param condition Condition to 'AND' with.
     * @return New top AND node, new root.
     */
    fun and(condition: SearchCondition): SearchConditionTreeNode {
        val node = SearchConditionTreeNode.Builder(condition).build()
        return and(node)
    }

    /**
     * Adds the provided node as the second argument of an AND
     * clause to this node.
     *
     * @param node Node to 'AND' with.
     * @return New top AND node, new root.
     */
    fun and(node: SearchConditionTreeNode): SearchConditionTreeNode {
        leafSet.addAll(node.getLeafSet())

        conditionsRoot = conditionsRoot?.let {
            SearchConditionTreeNode.Builder(it)
                .and(node)
                .build()
        } ?: node

        return conditionsRoot!!
    }

    /**
     * Adds the provided condition as the second argument of an OR
     * clause to this node.
     *
     * @param condition Condition to 'OR' with.
     * @return New top OR node, new root.
     */
    fun or(condition: SearchCondition): SearchConditionTreeNode {
        val node = SearchConditionTreeNode.Builder(condition).build()
        return or(node)
    }

    /**
     * Adds the provided node as the second argument of an OR
     * clause to this node.
     *
     * @param node Node to 'OR' with.
     * @return New top OR node, new root.
     */
    fun or(node: SearchConditionTreeNode): SearchConditionTreeNode {
        leafSet.addAll(node.getLeafSet())

        conditionsRoot = conditionsRoot?.let {
            SearchConditionTreeNode.Builder(it)
                .or(node)
                .build()
        } ?: node

        return conditionsRoot!!
    }

    /**
     * TODO
     * FOR NOW: And the folder with the root.
     *
     * Add the folder as another folder to search in. The folder
     * will be added AND to the root if no 'folder subtree' was found.
     * Otherwise the folder will be added OR to that tree.
     */
    fun addAllowedFolder(folderId: FolderId) {
        /*
         *  TODO find folder sub-tree
         *          - do and on root of it & rest of search
         *          - do or between folder nodes
         */
        conditionsRoot = and(folderCondition(folderId))
    }

    /**
     * TODO make this more advanced!
     * This is a temporary solution that does NOT WORK for
     * real searches because of possible extra conditions to a folder requirement.
     *
     * A folder saved by its legacy number is only read if the search covers exactly one account, see
     * [parseFolderConditionValue].
     */
    val folderIds: List<FolderId>
        get() {
            val accountId = accountIdSet.singleOrNull()
            return leafSet
                .mapNotNull { node ->
                    node.condition?.takeIf {
                        it.field == MessageSearchField.FOLDER && it.attribute == SearchAttribute.EQUALS
                    }?.value?.let { value -> parseFolderConditionValue(value, accountId) }
                }
        }

    /**
     * Safely gets a folder ID at the specified index, returning null if the index is out of bounds.
     * This helps prevent IndexOutOfBoundsException when accessing folder IDs.
     *
     * @param index The index of the folder ID to get
     * @return The folder ID at the specified index, or null if the index is out of bounds
     */
    fun getFolderIdAtIndexOrNull(index: Int): FolderId? {
        return folderIds.getOrNull(index)
    }

    /**
     * The thread this search shows, or `null` if it shows no single thread.
     *
     * A thread saved by its legacy number is only read if the search covers exactly one account, see
     * [parseThreadConditionValue].
     */
    val threadId: ThreadId?
        get() {
            val accountId = accountIdSet.singleOrNull()
            return leafSet
                .firstOrNull { node -> node.condition?.field == MessageSearchField.THREAD_ID }
                ?.condition?.value?.let { value -> parseThreadConditionValue(value, accountId) }
        }

    /**
     * TODO THIS HAS TO GO!!!!
     * very dirty fix for remotesearch support atm
     */
    val remoteSearchArguments: String?
        get() = leafSet.firstNotNullOfOrNull { node ->
            node.condition?.takeIf {
                it.field == MessageSearchField.SUBJECT || it.field == MessageSearchField.SENDER
            }?.value
        }

    /**
     * Returns all the account uuids that this search will try to match against. Might be an empty array, in which
     * case all accounts should be included in the search.
     */
    override val accountIds: Set<AccountId>
        get() = accountIdSet.toSet()

    /**
     * Retrieves the first account ID from the set of account IDs.
     *
     * @return The first [AccountId] from the set of account IDs.
     */
    fun getFirstAccountId(): AccountId = accountIdSet.first()

    /**
     * Returns whether or not to search all accounts.
     *
     * @return `true` if all accounts should be searched.
     */
    fun searchAllAccounts(): Boolean = accountIdSet.isEmpty()

    /**
     * Returns the conditions to run this search against one account's messages, or `null` if the account doesn't take
     * part in the search.
     *
     * Folder IDs differ between accounts, so a [LocalMessageSearchType.Unified] search names its folder per account:
     * [folderIdOf] returns the account's folder ID for a folder role, or `null` if the account doesn't have
     * that folder. Conditions on the legacy integrate flag are ignored. Other searches return [conditions].
     */
    @Suppress("ReturnCount")
    fun conditionsForAccount(folderIdOf: (FolderRole) -> FolderId?): SearchConditionTreeNode? {
        val unifiedType = type as? LocalMessageSearchType.Unified ?: return conditions
        val role = when (val folder = unifiedType.folder) {
            is UnifiedFolderSelection.Special -> folder.role
        }
        val folderId = folderIdOf(role) ?: return null

        val folderCondition = folderCondition(folderId)
        val otherConditions = conditionsRoot?.withoutField(MessageSearchField.INTEGRATE)
        return otherConditions?.let { SearchConditionTreeNode.Builder(it).and(folderCondition).build() }
            ?: SearchConditionTreeNode.Builder(folderCondition).build()
    }

    /**
     * Names the folder by the text form of its ID, so the search doesn't depend on the database it runs against.
     */
    private fun folderCondition(folderId: FolderId): SearchCondition {
        return SearchCondition(MessageSearchField.FOLDER, SearchAttribute.EQUALS, folderId.toString())
    }

    /**
     * Get the condition tree.
     *
     * @return The root node of the related conditions tree.
     */
    override val conditions: SearchConditionTreeNode
        get() = conditionsRoot ?: SearchConditionTreeNode.Builder(
            SearchCondition(MessageSearchField.SUBJECT, SearchAttribute.CONTAINS, ""),
        ).build()

    override fun toString(): String = buildString {
        append("LocalSearch(")
        append("id='").append(id).append("', ")
        append("type=").append(type).append(", ")
        append("isManualSearch=").append(isManualSearch).append(", ")
        append("accountUuidSet=").append(accountIdSet).append(", ")
        append("conditionsRoot=").append(conditionsRoot).append(", ")
        append("leafSet=").append(leafSet)
        append(")")
    }

    companion object {
        /**
         * Creates a search for the folder with the given [role] in every account.
         */
        fun createUnifiedSearch(role: FolderRole): LocalMessageSearch = LocalMessageSearch().apply {
            id = UnifiedAccountId
            type = LocalMessageSearchType.Unified(UnifiedFolderSelection.Special(role))
        }
    }
}
