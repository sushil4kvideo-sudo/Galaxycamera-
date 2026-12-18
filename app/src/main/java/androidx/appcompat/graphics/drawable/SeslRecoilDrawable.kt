package androidx.appcompat.graphics.drawable

import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.RippleDrawable
import android.util.AttributeSet
import android.util.Xml
import com.example.R
import org.xmlpull.v1.XmlPullParser

/**
 * Compatibility implementation of Samsung One UI [SeslRecoilDrawable] using [RippleDrawable].
 */
open class SeslRecoilDrawable : RippleDrawable(
    ColorStateList.valueOf(0x1AFFFFFF),
    null,
    null
) {

    override fun inflate(
        r: Resources,
        parser: XmlPullParser,
        attrs: AttributeSet,
        theme: Resources.Theme?
    ) {
        val recoilColorAttr = intArrayOf(R.attr.seslRecoilColor)
        val aColor = theme?.obtainStyledAttributes(attrs, recoilColorAttr, 0, 0)
            ?: r.obtainAttributes(attrs, recoilColorAttr)
        val recoilColor: ColorStateList? = try {
            aColor.getColorStateList(0) ?: ColorStateList.valueOf(
                aColor.getColor(0, Color.TRANSPARENT)
            ).takeIf { aColor.hasValue(0) }
        } finally {
            aColor.recycle()
        }
        if (recoilColor != null) {
            setColor(recoilColor)
        }

        val recoilRadiusAttr = intArrayOf(R.attr.seslRecoilRadius)
        val aRadius = theme?.obtainStyledAttributes(attrs, recoilRadiusAttr, 0, 0)
            ?: r.obtainAttributes(attrs, recoilRadiusAttr)
        try {
            if (aRadius.hasValue(0)) {
                val rPx = aRadius.getDimensionPixelSize(0, -1)
                if (rPx >= 0) {
                    radius = rPx
                }
            }
        } finally {
            aRadius.recycle()
        }

        val recoilMaskAttr = intArrayOf(R.attr.seslRecoilMask)
        val aMask = theme?.obtainStyledAttributes(attrs, recoilMaskAttr, 0, 0)
            ?: r.obtainAttributes(attrs, recoilMaskAttr)
        val maskDrawable: Drawable? = try {
            aMask.getDrawable(0)
        } catch (_: Throwable) {
            null
        } finally {
            aMask.recycle()
        }

        var hasMaskLayer = false
        val innerDepth = parser.depth + 1
        var type = parser.next()
        while (type != XmlPullParser.END_DOCUMENT &&
            (parser.depth >= innerDepth || type != XmlPullParser.END_TAG)
        ) {
            if (type == XmlPullParser.START_TAG) {
                if (parser.name == "item") {
                    val itemAttrs = Xml.asAttributeSet(parser)
                    val idAttr = intArrayOf(android.R.attr.id)
                    val aId = theme?.obtainStyledAttributes(itemAttrs, idAttr, 0, 0)
                        ?: r.obtainAttributes(itemAttrs, idAttr)
                    val id = try {
                        aId.getResourceId(0, -1)
                    } finally {
                        aId.recycle()
                    }

                    val drAttr = intArrayOf(android.R.attr.drawable)
                    val aDr = theme?.obtainStyledAttributes(itemAttrs, drAttr, 0, 0)
                        ?: r.obtainAttributes(itemAttrs, drAttr)
                    var dr: Drawable? = try {
                        aDr.getDrawable(0)
                    } catch (_: Throwable) {
                        null
                    } finally {
                        aDr.recycle()
                    }

                    if (dr == null) {
                        var nextType = parser.next()
                        while (nextType == XmlPullParser.TEXT) {
                            nextType = parser.next()
                        }
                        if (nextType == XmlPullParser.START_TAG) {
                            dr = runCatching {
                                Drawable.createFromXmlInner(r, parser, itemAttrs, theme)
                            }.getOrNull()
                        }
                    }

                    if (dr != null) {
                        val idx = addLayer(dr)
                        if (id != -1) {
                            setId(idx, id)
                            if (id == android.R.id.mask) {
                                hasMaskLayer = true
                            }
                        }
                    }
                } else {
                    val childAttrs = Xml.asAttributeSet(parser)
                    val dr = runCatching {
                        Drawable.createFromXmlInner(r, parser, childAttrs, theme)
                    }.getOrNull()
                    if (dr != null) {
                        addLayer(dr)
                    }
                }
            }
            type = parser.next()
        }

        if (maskDrawable != null && !hasMaskLayer) {
            val idx = addLayer(maskDrawable)
            setId(idx, android.R.id.mask)
        }
    }
}
