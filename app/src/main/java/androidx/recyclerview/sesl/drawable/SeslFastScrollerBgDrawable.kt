package androidx.recyclerview.sesl.drawable

import android.content.res.Resources
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import org.xmlpull.v1.XmlPullParser

/**
 * Compatibility implementation of Samsung's SeslFastScrollerBgDrawable.
 */
class SeslFastScrollerBgDrawable : GradientDrawable() {

    override fun inflate(
        r: Resources,
        parser: XmlPullParser,
        attrs: AttributeSet,
        theme: Resources.Theme?
    ) {
        super.inflate(r, parser, attrs, theme)
        shape = RECTANGLE
        cornerRadius = 999f
        val colorAttr = intArrayOf(android.R.attr.color)
        val a = theme?.obtainStyledAttributes(attrs, colorAttr, 0, 0)
            ?: r.obtainAttributes(attrs, colorAttr)
        try {
            if (a.hasValue(0)) {
                setColor(a.getColor(0, Color.BLACK))
            }
        } finally {
            a.recycle()
        }
    }
}
