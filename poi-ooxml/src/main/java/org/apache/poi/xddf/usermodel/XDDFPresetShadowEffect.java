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

import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.apache.poi.util.Units;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPresetShadowEffect;

/**
 * A preset shadow effect.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFPresetShadowEffect {
    private final CTPresetShadowEffect effect;

    @Internal
    public XDDFPresetShadowEffect(CTPresetShadowEffect effect) {
        this.effect = effect;
    }

    @Internal
    public CTPresetShadowEffect getXmlObject() {
        return effect;
    }

    public PresetShadow getPreset() {
        return PresetShadow.valueOf(effect.getPrst());
    }

    public void setPreset(PresetShadow preset) {
        effect.setPrst(preset.underlying);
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
            if (distance < 0) {
                throw new IllegalArgumentException("distance must be non-negative");
            }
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
            if (direction < 0.0 || 360.0 <= direction) {
                throw new IllegalArgumentException("direction must be in the range [0, 360).");
            }
            effect.setDir(Angles.degreesToAttribute(direction));
        }
    }

    public XDDFColor getColor() {
        return XDDFColorChoice.get(effect);
    }

    public void setColor(XDDFColor color) {
        XDDFColorChoice.set(effect, color);
    }
}
