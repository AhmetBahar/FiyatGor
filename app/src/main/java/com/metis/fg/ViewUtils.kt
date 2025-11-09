// ViewUtils.kt - Extension functions için
package com.metis.fg

import android.view.View
import android.view.ViewGroup

/**
 * View extension function to find a view by tag recursively
 */
inline fun <reified T : View> View.findViewWithTag(tag: String): T? {
    if (this.tag == tag && this is T) {
        return this
    }

    if (this is ViewGroup) {
        for (i in 0 until childCount) {
            val found = getChildAt(i).findViewWithTag<T>(tag)
            if (found != null) {
                return found
            }
        }
    }

    return null
}