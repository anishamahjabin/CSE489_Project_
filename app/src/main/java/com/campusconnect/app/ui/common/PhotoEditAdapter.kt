package com.campusconnect.app.ui.common

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.databinding.ItemPhotoAddBinding
import com.campusconnect.app.databinding.ItemPhotoEditBinding
import com.campusconnect.app.ui.lostfound.LostFoundEditViewModel.PhotoItem

/**
 * The photo strip on create/edit forms: up to 3 photos, each with a remove button,
 * followed by an "Add photo" tile while there is room.
 */
class PhotoEditAdapter(
    private val onAdd: () -> Unit,
    private val onRemove: (PhotoItem) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var photos: List<PhotoItem> = emptyList()
    private var canAdd = true

    fun submit(photos: List<PhotoItem>, canAdd: Boolean) {
        val old = this.photos.size + if (this.canAdd) 1 else 0
        this.photos = photos
        this.canAdd = canAdd
        notifyItemRangeRemoved(0, old)
        notifyItemRangeInserted(0, itemCount)
    }

    override fun getItemCount() = photos.size + if (canAdd) 1 else 0

    override fun getItemViewType(position: Int) = if (position < photos.size) TYPE_PHOTO else TYPE_ADD

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_PHOTO) PhotoHolder(ItemPhotoEditBinding.inflate(inflater, parent, false))
        else AddHolder(ItemPhotoAddBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is PhotoHolder -> holder.bind(photos[position], position)
            is AddHolder -> holder.binding.root.setOnClickListener { onAdd() }
        }
    }

    inner class PhotoHolder(private val binding: ItemPhotoEditBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: PhotoItem, position: Int) {
            val context = binding.root.context
            when (item) {
                is PhotoItem.Saved -> ImageLoader.loadBase64(binding.image, "edit/${item.index}", item.base64, R.drawable.placeholder_photo)
                is PhotoItem.Picked -> ImageLoader.loadUri(binding.image, context.contentResolver, item.uri, R.drawable.placeholder_photo)
            }
            binding.image.contentDescription = context.getString(
                if (position == 0) R.string.cd_photo_cover else R.string.cd_photo_number, position + 1
            )
            binding.buttonRemove.contentDescription = context.getString(R.string.cd_remove_photo, position + 1)
            binding.buttonRemove.setOnClickListener { onRemove(item) }
        }
    }

    class AddHolder(val binding: ItemPhotoAddBinding) : RecyclerView.ViewHolder(binding.root)

    private companion object {
        const val TYPE_PHOTO = 0
        const val TYPE_ADD = 1
    }
}
