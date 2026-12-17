package android.src.main

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout

class NoEdgeDrawerLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
): DrawerLayout(context, attrs, defStyleAttr) {
    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        return isAnyDrawerVisible() && super.onInterceptTouchEvent(ev)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        return isAnyDrawerVisible() && super.onTouchEvent(ev)
    }

    private fun isAnyDrawerVisible(): Boolean =
        isDrawerVisible(GravityCompat.START) || isDrawerVisible(GravityCompat.END)
}
