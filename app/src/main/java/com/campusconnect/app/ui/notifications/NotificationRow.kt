package com.campusconnect.app.ui.notifications

import androidx.annotation.StringRes
import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.Notice

/** One row of the notification center. [key] identifies it across list updates. */
sealed interface NotificationRow {
    val key: String

    data class Header(@StringRes val titleRes: Int) : NotificationRow {
        override val key get() = "header:$titleRes"
    }

    /** A notice posted since my last visit; [isNew] until I open it or mark all as read. */
    data class Announcement(val notice: Notice, val isNew: Boolean) : NotificationRow {
        override val key get() = "notice:${notice.id}"
    }

    data class Item(val item: AppNotification) : NotificationRow {
        override val key get() = "item:${item.id}"
    }
}
