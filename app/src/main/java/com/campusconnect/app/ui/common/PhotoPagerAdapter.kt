package com.campusconnect.app.ui.common

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.campusconnect.app.R
import com.campusconnect.app.databinding.ItemPhotoPageBinding

/** Pages of a photo carousel (ViewPager2). Each photo is Base64 JPEG text. */
class PhotoPagerAdapter(private val keyPrefix: String) : RecyclerView.Adapter<PhotoPagerAdapter.ViewHolder>() {

    private var photos: List<String> = emptyList()
    private var description: (position: Int, count: Int) -> String = { _, _ -> "" }

    @SuppressLint("NotifyDataSetChanged") // at most 3 photos, replaced all at once
    fun submit(photos: List<String>, description: (position: Int, count: Int) -> String) {
        this.photos = photos
        this.description = description
        notifyDataSetChanged()
    }

    override fun getItemCount() = photos.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemPhotoPageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        ImageLoader.loadBase64(holder.binding.image, "$keyPrefix/$position", photos[position], R.drawable.placeholder_photo)
        holder.binding.image.contentDescription = description(position, photos.size)
    }

    class ViewHolder(val binding: ItemPhotoPageBinding) : RecyclerView.ViewHolder(binding.root)
}
