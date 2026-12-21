package com.alifdiaz.galeri

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout

/** FrameLayout persegi: tingginya selalu sama dengan lebarnya. */
class SquareFrameLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, widthMeasureSpec)
    }
}
