package net.thunderbird.components.ui.bolt.atom.icon

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Outbox
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AllInbox
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Attachment
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Drafts
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Report
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.ui.graphics.vector.ImageVector
import net.thunderbird.components.ui.bolt.atom.icon.dualtone.DualToneWarningIcon
import net.thunderbird.components.ui.bolt.atom.icon.filled.FilledDotIcon
import net.thunderbird.components.ui.bolt.atom.icon.filled.FilledStarIcon
import net.thunderbird.components.ui.bolt.atom.icon.filled.FilledThundermail
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlineBugReport
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedAccountIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedBadgeIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedBankIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedBookIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedDescriptionIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedDownloadIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedDriveFileMove
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedEncrypted
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedFavoriteFolderIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedFingerprintIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedFlowerIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedFolderManagedIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedGameIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedGroupIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedHearthIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedImageIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedLockIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedMarkEmailRead
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedMarkEmailUnread
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedOpenInNewIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedPersonIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedPetsIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedQrCode
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedReply
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedReplyAll
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedRocketIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedSchoolIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedSmileIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedSpaIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedStarIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedUploadIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedWarningIcon
import net.thunderbird.components.ui.bolt.atom.icon.outlined.OutlinedWorkIcon

/**
 * Collection of standard icons for the design system using a 24x24 base grid.
 *
 * They are organized by style: [Filled], [Outlined], and [DualTone].
 * It acts as a facade, allowing for a gradual transition from Material Icons to custom icons
 * without requiring changes in consumer code.
 *
 * Icons are defined as `val` properties. Direct assignment is used as the underlying Material and custom icons
 * are already efficiently cached singletons.
 */
object Icons {

    /**
     * Icons with dual tone style.
     */
    object DualTone {
        val Warning: ImageVector = DualToneWarningIcon
    }

    /**
     * Icons with filled style.
     */
    object Filled {
        val Cancel: ImageVector = Icons.Filled.Cancel
        val CheckCircle: ImageVector = Icons.Filled.CheckCircle
        val Dot: ImageVector = FilledDotIcon
        val Notifications: ImageVector = Icons.Filled.Notifications
        val Person: ImageVector = Icons.Filled.Person
        val Star: ImageVector = FilledStarIcon
        val Thundermail: ImageVector = FilledThundermail
        val Warning: ImageVector = Icons.Filled.Warning
    }

    /**
     * Icons with outlined style.
     */
    object Outlined {
        val Account: ImageVector = OutlinedAccountIcon
        val AccountCircle: ImageVector = Icons.Outlined.AccountCircle
        val Add: ImageVector = Icons.Outlined.Add
        val AllInbox: ImageVector = Icons.Outlined.AllInbox
        val Archive: ImageVector = Icons.Outlined.Archive
        val Attachment: ImageVector = Icons.Outlined.Attachment
        val ArrowBack: ImageVector = Icons.AutoMirrored.Outlined.ArrowBack

        val Badge: ImageVector = OutlinedBadgeIcon
        val Bank: ImageVector = OutlinedBankIcon
        val Book: ImageVector = OutlinedBookIcon
        val BugReport: ImageVector = OutlineBugReport

        val Check: ImageVector = Icons.Outlined.Check
        val CheckCircle: ImageVector = Icons.Outlined.CheckCircle
        val Close: ImageVector = Icons.Outlined.Close
        val Code: ImageVector = Icons.Outlined.Code

        val Delete: ImageVector = Icons.Outlined.Delete
        val Description: ImageVector = OutlinedDescriptionIcon
        val Drafts: ImageVector = Icons.Outlined.Drafts
        val Download: ImageVector = OutlinedDownloadIcon
        val DriveFileMove: ImageVector = OutlinedDriveFileMove

        val Encrypted: ImageVector = OutlinedEncrypted
        val ErrorOutline: ImageVector = Icons.Outlined.ErrorOutline
        val ExpandMore: ImageVector = Icons.Outlined.ExpandMore
        val ExpandLess: ImageVector = Icons.Outlined.ExpandLess

        val FavoriteFolder: ImageVector = OutlinedFavoriteFolderIcon
        val Fingerprint: ImageVector = OutlinedFingerprintIcon
        val Flower: ImageVector = OutlinedFlowerIcon
        val Folder: ImageVector = Icons.Outlined.Folder
        val FolderManaged: ImageVector = OutlinedFolderManagedIcon
        val FormatBold: ImageVector = Icons.Outlined.FormatBold
        val FormatClear: ImageVector = Icons.Outlined.FormatClear
        val FormatItalic: ImageVector = Icons.Outlined.FormatItalic
        val FormatListBulleted: ImageVector = Icons.AutoMirrored.Outlined.FormatListBulleted
        val FormatListNumbered: ImageVector = Icons.Outlined.FormatListNumbered
        val FormatQuote: ImageVector = Icons.Outlined.FormatQuote
        val FormatSize: ImageVector = Icons.Outlined.FormatSize
        val FormatStrikethrough: ImageVector = Icons.Outlined.FormatStrikethrough
        val FormatUnderlined: ImageVector = Icons.Outlined.FormatUnderlined

        val Game: ImageVector = OutlinedGameIcon
        val Group: ImageVector = OutlinedGroupIcon

        val Hearth: ImageVector = OutlinedHearthIcon

        val Image: ImageVector = OutlinedImageIcon
        val Inbox: ImageVector = Icons.Outlined.Inbox
        val Info: ImageVector = Icons.Outlined.Info

        val KeyboardArrowDown: ImageVector = Icons.Outlined.KeyboardArrowDown

        val Link: ImageVector = Icons.Outlined.Link
        val LinkOff: ImageVector = Icons.Outlined.LinkOff
        val Lock: ImageVector = OutlinedLockIcon

        val MarkEmailRead: ImageVector = OutlinedMarkEmailRead
        val MarkEmailUnread: ImageVector = OutlinedMarkEmailUnread

        val Menu: ImageVector = Icons.Outlined.Menu
        val MoreVert: ImageVector = Icons.Outlined.MoreVert

        val OpenInNew: ImageVector = OutlinedOpenInNewIcon
        val Outbox: ImageVector = Icons.Filled.Outbox

        val Person: ImageVector = OutlinedPersonIcon
        val Pets: ImageVector = OutlinedPetsIcon

        val QrCode: ImageVector = OutlinedQrCode

        val Redo: ImageVector = Icons.AutoMirrored.Outlined.Redo
        val Reply: ImageVector = OutlinedReply
        val ReplyAll: ImageVector = OutlinedReplyAll
        val Report: ImageVector = Icons.Outlined.Report
        val Rocket: ImageVector = OutlinedRocketIcon

        val School: ImageVector = OutlinedSchoolIcon
        val Security: ImageVector = Icons.Outlined.Security
        val Send: ImageVector = Icons.AutoMirrored.Outlined.Send
        val Settings: ImageVector = Icons.Outlined.Settings
        val Smile: ImageVector = OutlinedSmileIcon
        val Spa: ImageVector = OutlinedSpaIcon
        val Star: ImageVector = OutlinedStarIcon
        val Sync: ImageVector = Icons.Outlined.Sync

        val Undo: ImageVector = Icons.AutoMirrored.Outlined.Undo
        val Upload: ImageVector = OutlinedUploadIcon

        val Visibility: ImageVector = Icons.Outlined.Visibility
        val VisibilityOff: ImageVector = Icons.Filled.VisibilityOff

        val Warning: ImageVector = OutlinedWarningIcon
        val Work: ImageVector = OutlinedWorkIcon
    }
}
