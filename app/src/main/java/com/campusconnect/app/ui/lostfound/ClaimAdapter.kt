package com.campusconnect.app.ui.lostfound

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Claim
import com.campusconnect.app.databinding.ItemClaimBinding
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.Names

/** Claims on the owner's found post: who, their answer, and Approve / Reject while pending. */
class ClaimAdapter(
    private val onDecide: (claim: Claim, approve: Boolean) -> Unit
) : ListAdapter<Claim, ClaimAdapter.ViewHolder>(Diff) {

    var actionsEnabled: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                notifyItemRangeChanged(0, itemCount)
            }
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemClaimBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(private val binding: ItemClaimBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(claim: Claim) {
            val context = binding.root.context
            binding.textAvatar.text = Names.initials(claim.claimantName)
            binding.textName.text = claim.claimantName
            binding.textDate.text = DateFormats.dateTime(claim.createdAt)
            binding.textAnswer.text = context.getString(R.string.lf_claim_answer, claim.answer)
            val pending = claim.status == Claim.STATUS_PENDING
            binding.actions.isVisible = pending
            binding.textStatus.isVisible = !pending
            binding.textStatus.setText(
                if (claim.status == Claim.STATUS_APPROVED) R.string.lf_claim_status_approved else R.string.lf_claim_status_rejected
            )
            binding.buttonApprove.isEnabled = actionsEnabled
            binding.buttonReject.isEnabled = actionsEnabled
            binding.buttonApprove.contentDescription = context.getString(R.string.cd_approve_claim, claim.claimantName)
            binding.buttonReject.contentDescription = context.getString(R.string.cd_reject_claim, claim.claimantName)
            binding.buttonApprove.setOnClickListener { onDecide(claim, true) }
            binding.buttonReject.setOnClickListener { onDecide(claim, false) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<Claim>() {
        override fun areItemsTheSame(a: Claim, b: Claim) = a.claimantUid == b.claimantUid
        override fun areContentsTheSame(a: Claim, b: Claim) = a == b
    }
}
