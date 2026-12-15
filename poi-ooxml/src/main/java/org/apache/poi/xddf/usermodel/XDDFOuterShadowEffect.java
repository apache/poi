/* ====================================================================
   Licensed to the Apache Software Foundation (ASF) under one or more
   contributor license agreements.  See the NOTICE file distributed with
   this work for additional information regarding copyright ownership.
   The ASF licenses this file to You under the Apache License, Version 2.0
   (the "License"); you may not use this file except in compliance with
   the License.  You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
==================================================================== */

package org.apache.poi.xddf.usermodel;

import org.apache.poi.ooxml.util.POIXMLUnits;
import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.apache.poi.util.MathUtil;
import org.apache.poi.util.Units;
import org.openxmlformats.schemas.drawingml.x2006.main.CTOuterShadowEffect;
import org.openxmlformats.schemas.drawingml.x2006.main.CTSchemeColor;

/**
 * An outer shadow effect.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFOuterShadowEffect {
    private final CTOuterShadowEffect effect;

    @Internal
    public XDDFOuterShadowEffect(CTOuterShadowEffect effect) {
        this.effect = effect;
    }

    @Internal
    public CTOuterShadowEffect getXmlObject() {
        return effect;
    }

    @Internal
    public CTSchemeColor getSchemeColor() {
        return effect.getSchemeClr();
    }

    public XDDFColor getColor() {
        return XDDFColorChoice.get(effect);
    }

    public void setColor(XDDFColor color) {
        XDDFColorChoice.set(effect, color);
    }

    public Double getDistance() {
        return effect.isSetDist() ? Units.toPoints(effect.getDist()) : null;
    }

    public void setDistance(Double distance) {
        if (distance == null) {
            if (effect.isSetDist()) {
                effect.unsetDist();
            }
        } else {
            effect.setDist(Units.toEMU(distance));
        }
    }

    public Double getDirection() {
        return effect.isSetDir() ? Angles.attributeToDegrees(effect.getDir()) : null;
    }

    public void setDirection(Double direction) {
        if (direction == null) {
            if (effect.isSetDir()) {
                effect.unsetDir();
            }
        } else {
            effect.setDir(Angles.degreesToAttribute(direction));
        }
    }

    public Double getBlurRadius() {
        return effect.isSetBlurRad() ? Units.toPoints(effect.getBlurRad()) : null;
    }

    public void setBlurRadius(Double blurRadius) {
        if (blurRadius == null) {
            if (effect.isSetBlurRad()) {
                effect.unsetBlurRad();
            }
        } else {
            effect.setBlurRad(Units.toEMU(blurRadius));
        }
    }

    public Double getScaleHorizontal() {
        return effect.isSetSx() ? POIXMLUnits.parsePercent(effect.xgetSx()) / 100_000d : null;
    }

    public void setScaleHorizontal(Double scale) {
        if (scale == null) {
            if (effect.isSetSx()) {
                effect.unsetSx();
            }
        } else {
            effect.setSx(MathUtil.safeDoubleToInt(scale * 100_000));
        }
    }

    public Double getScaleVertical() {
        return effect.isSetSy() ? POIXMLUnits.parsePercent(effect.xgetSy()) / 100_000d : null;
    }

    public void setScaleVertical(Double scale) {
        if (scale == null) {
            if (effect.isSetSy()) {
                effect.unsetSy();
            }
        } else {
            effect.setSy(MathUtil.safeDoubleToInt(scale * 100_000));
        }
    }

    public RectangleAlignment getAlignment() {
        return effect.isSetAlgn() ? RectangleAlignment.valueOf(effect.getAlgn()) : null;
    }

    public void setAlignment(RectangleAlignment alignment) {
        if (alignment == null) {
            if (effect.isSetAlgn()) {
                effect.unsetAlgn();
            }
        } else {
            effect.setAlgn(alignment.underlying);
        }
    }

    /**
     * @return whether the shadow offset rotates and flips with its shape; true when unset (the default)
     */
    public boolean isRotateWithShape() {
        return !effect.isSetRotWithShape() || effect.getRotWithShape();
    }

    public void setRotateWithShape(Boolean rotate) {
        if (rotate == null) {
            if (effect.isSetRotWithShape()) {
                effect.unsetRotWithShape();
            }
        } else {
            effect.setRotWithShape(rotate);
        }
    }
}
