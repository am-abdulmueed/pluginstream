package com.lagradost.cloudstream3.ui.settings

import android.app.Activity
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.color.MaterialColors
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.databinding.DialogAppIconPickerBinding
import com.lagradost.cloudstream3.databinding.ItemAppIconPickerBinding
import com.lagradost.cloudstream3.ui.settings.Globals.EMULATOR
import com.lagradost.cloudstream3.ui.settings.Globals.PHONE
import com.lagradost.cloudstream3.ui.settings.Globals.isLayout
import com.lagradost.cloudstream3.utils.UIHelper.dismissSafe

private class AppIconPickerAdapter(
    private val items: List<AppIcons.Option>,
    private val selectedId: String,
    private val onSelected: (AppIcons.Option) -> Unit,
) : RecyclerView.Adapter<AppIconPickerAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemAppIconPickerBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(option: AppIcons.Option) {
            binding.iconPreview.setImageResource(option.preview)
            binding.iconName.text = binding.root.context.getString(option.label)

            val isSelected = option.id == selectedId
            binding.iconOptionRoot.strokeColor = MaterialColors.getColor(
                binding.root,
                if (isSelected) androidx.appcompat.R.attr.colorPrimary else R.attr.dividerColor,
            )

            binding.iconOptionContent.setOnClickListener { onSelected(option) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemAppIconPickerBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(items[position])

    override fun getItemCount(): Int = items.size
}

fun Activity.showAppIconPickerDialog(
    selectedId: String,
    title: String,
    onSelected: (AppIcons.Option) -> Unit,
) {
    val binding = DialogAppIconPickerBinding.inflate(layoutInflater)
    val dialog = BottomSheetDialog(this)
    dialog.setContentView(binding.root)

    binding.text1.text = title
    if (isLayout(PHONE or EMULATOR)) {
        binding.dragHandle.isVisible = true
    }

    binding.iconList.layoutManager = GridLayoutManager(this, 2)
    binding.iconList.adapter = AppIconPickerAdapter(AppIcons.options, selectedId) { option ->
        onSelected(option)
        dialog.dismissSafe(this)
    }

    dialog.show()
}
