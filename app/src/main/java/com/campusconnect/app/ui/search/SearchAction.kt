package com.campusconnect.app.ui.search

import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import androidx.core.view.MenuProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import com.campusconnect.app.R
import com.campusconnect.app.data.model.SearchScope
import com.campusconnect.app.ui.Router

/** Adds a search icon to the toolbar while this tab is showing; it opens Search on [scope]. */
fun Fragment.addSearchAction(scope: SearchScope) {
    requireActivity().addMenuProvider(object : MenuProvider {
        override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) = menuInflater.inflate(R.menu.menu_search, menu)

        override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
            if (menuItem.itemId != R.id.action_search) return false
            Router.openSearch(this@addSearchAction, scope)
            return true
        }
    }, viewLifecycleOwner, Lifecycle.State.RESUMED)
}
