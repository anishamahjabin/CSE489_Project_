package com.campusconnect.app.ui.admin

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.databinding.FragmentAdminListBinding
import com.campusconnect.app.ui.common.LoadMoreFooterAdapter
import com.campusconnect.app.ui.common.hide
import com.campusconnect.app.ui.common.setupStyled
import com.campusconnect.app.ui.common.showEmpty
import com.campusconnect.app.ui.common.showError
import com.campusconnect.app.ui.common.showLoading
import com.campusconnect.app.ui.common.showSnackbar
import com.campusconnect.app.util.UiState

/**
 * Base for the admin list screens (fragment_admin_list.xml): pull to refresh, 20 rows per
 * page, loading / empty / error states, the admin guard. Subclasses turn items into
 * [AdminRow]s and switch on the search box, filter chips or the "New" button they need.
 */
abstract class AdminListFragment<T> : Fragment() {

    private var _binding: FragmentAdminListBinding? = null
    protected val binding get() = _binding!!

    protected abstract val viewModel: AdminListViewModel<T>

    @Suppress("UNCHECKED_CAST")
    private val adapter = AdminRowAdapter { row -> onRowClick(row.item as T) }
    private val footer = LoadMoreFooterAdapter { viewModel.loadMore() }

    @DrawableRes protected open val emptyIcon: Int = R.drawable.ic_inbox
    @StringRes protected open val emptyTitle: Int = R.string.admin_list_empty_title

    protected abstract fun row(item: T): AdminRow

    protected open fun onRowClick(item: T) = Unit

    /** Search box, chips, the "New" button… (called once the views exist). */
    protected open fun setUpExtras() = Unit

    /** "Clear filters" on a filtered empty list. */
    protected open fun clearFilters() = Unit

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        requireAdmin()
        listenAdminMessages()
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
        binding.swipeRefresh.setupStyled(binding.recycler) { viewModel.refresh() }
        setUpExtras()

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.recycler.visibility = if (state is UiState.Success) View.VISIBLE else View.INVISIBLE
            when (state) {
                is UiState.Loading -> binding.stateView.showLoading(skeleton = true)
                is UiState.Success -> {
                    binding.stateView.hide()
                    adapter.submitList(state.data.map(::row))
                }
                is UiState.Empty -> {
                    adapter.submitList(emptyList())
                    if (state.filtered) {
                        binding.stateView.showEmpty(emptyIcon, emptyTitle, state.messageRes, R.string.action_clear_filters, ::clearFilters)
                    } else {
                        binding.stateView.showEmpty(emptyIcon, emptyTitle, state.messageRes)
                    }
                }
                is UiState.Error -> binding.stateView.showError(state.messageRes) { viewModel.retry() }
                null -> Unit
            }
        }
        viewModel.footer.observe(viewLifecycleOwner) { footer.state = it }
        viewModel.refreshing.observe(viewLifecycleOwner) { binding.swipeRefresh.isRefreshing = it }
        viewModel.message.observe(viewLifecycleOwner) { oneShot ->
            oneShot.getContentIfNotHandled()?.let { showSnackbar(it) }
        }
        viewModel.start()
    }

    override fun onResume() {
        super.onResume()
        viewModel.reloadIfChanged()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recycler.adapter = null
        _binding = null
    }

    private companion object {
        const val LOAD_MORE_AHEAD = 5
    }
}
