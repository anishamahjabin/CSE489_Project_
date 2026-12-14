package com.campusconnect.app.ui.notifications

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.core.view.MenuProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.databinding.FragmentNotificationsBinding
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.LoadMoreFooterAdapter
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.setupStyled
import com.campusconnect.app.ui.common.showEmpty
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.util.UiState

/**
 * Notification center (Home bell): new announcements + my notifications.
 * Tap = open (through [Router]); swipe = dismiss; menu = Mark all as read, Settings.
 */
class NotificationsFragment : Fragment() {

    private var _binding: FragmentNotificationsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: NotificationsViewModel by viewModels { NotificationsViewModel.Factory }

    private val adapter = NotificationAdapter(onClick = ::open, onDismiss = { viewModel.dismiss(it) })
    private val footer = LoadMoreFooterAdapter { viewModel.loadMore() }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentNotificationsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val layoutManager = LinearLayoutManager(requireContext())
        binding.recycler.layoutManager = layoutManager
        binding.recycler.adapter = ConcatAdapter(adapter, footer)
        binding.recycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy > 0 && layoutManager.findLastVisibleItemPosition() >= adapter.itemCount - LOAD_MORE_AHEAD) {
                    viewModel.loadMore()
                }
            }
        })
        swipeToDismiss().attachToRecyclerView(binding.recycler)
        binding.swipeRefresh.setupStyled(binding.recycler) { viewModel.load(userInitiated = true) }

        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) =
                menuInflater.inflate(R.menu.menu_notifications, menu)

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean = when (menuItem.itemId) {
                R.id.action_mark_all_read -> {
                    viewModel.markAllRead()
                    true
                }
                R.id.action_notification_settings -> {
                    Router.openNotificationSettings(this@NotificationsFragment)
                    true
                }
                else -> false
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.recycler.visibility = if (state is UiState.Success) View.VISIBLE else View.INVISIBLE
            when (state) {
                is UiState.Loading -> binding.stateView.showLoading(skeleton = true)
                is UiState.Success -> {
                    binding.stateView.hide()
                    adapter.submitList(state.data)
                }
                is UiState.Empty -> {
                    adapter.submitList(emptyList())
                    binding.stateView.showEmpty(R.drawable.ic_notifications, R.string.notifications_empty_title, state.messageRes)
                }
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.load() }
                null -> Unit
            }
        }
        viewModel.footer.observe(viewLifecycleOwner) { footer.state = it }
        viewModel.refreshing.observe(viewLifecycleOwner) { binding.swipeRefresh.isRefreshing = it }
        viewModel.message.observe(viewLifecycleOwner) { oneShot ->
            oneShot.getContentIfNotHandled()?.let { showSnackbar(it) }
        }
    }

    private fun open(row: NotificationRow) {
        when (row) {
            is NotificationRow.Announcement -> {
                viewModel.onAnnouncementOpened(row.notice)
                Router.openNotice(this, row.notice.id)
            }
            is NotificationRow.Item -> {
                viewModel.onItemOpened(row.item)
                // Items without a screen (e.g. a warning) are just marked read.
                Router.open(this, row.item.route, row.item.args)
            }
            is NotificationRow.Header -> Unit
        }
    }

    private fun swipeToDismiss() = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT) {
        override fun getSwipeDirs(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder): Int {
            val position = viewHolder.bindingAdapterPosition
            val ours = viewHolder.bindingAdapter === adapter && position != RecyclerView.NO_POSITION
            return if (ours && adapter.isDismissible(position)) super.getSwipeDirs(recyclerView, viewHolder) else 0
        }

        override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder) = false

        override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
            adapter.itemId(viewHolder.bindingAdapterPosition)?.let { viewModel.dismiss(it) }
        }
    })

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recycler.adapter = null
        _binding = null
    }

    private companion object {
        /** Start loading the next page this many rows before the end. */
        const val LOAD_MORE_AHEAD = 5
    }
}
