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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.openxmlformats.schemas.drawingml.x2006.main.CTDuotoneEffect;

/**
 * A duotone effect.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFDuotoneEffect {
    private final CTDuotoneEffect effect;

    @Internal
    public XDDFDuotoneEffect(CTDuotoneEffect effect) {
        this.effect = effect;
    }

    @Internal
    public CTDuotoneEffect getXmlObject() {
        return effect;
    }

    public List<XDDFColor> getColors() {
        List<XDDFColor> colors = new ArrayList<>();
        effect.getHslClrList().forEach(c -> colors.add(new XDDFColorHsl(c)));
        effect.getPrstClrList().forEach(c -> colors.add(new XDDFColorPreset(c)));
        effect.getSchemeClrList().forEach(c -> colors.add(new XDDFColorSchemeBased(c)));
        effect.getScrgbClrList().forEach(c -> colors.add(new XDDFColorRgbPercent(c)));
        effect.getSrgbClrList().forEach(c -> colors.add(new XDDFColorRgbBinary(c)));
        effect.getSysClrList().forEach(c -> colors.add(new XDDFColorSystemDefined(c)));
        return Collections.unmodifiableList(colors);
    }

    public void addColor(XDDFColor color) {
        if (color instanceof XDDFColorHsl hsl) {
            effect.addNewHslClr().set(hsl.getXmlObject());
        } else if (color instanceof XDDFColorPreset prst) {
            effect.addNewPrstClr().set(prst.getXmlObject());
        } else if (color instanceof XDDFColorSchemeBased scheme) {
            effect.addNewSchemeClr().set(scheme.getXmlObject());
        } else if (color instanceof XDDFColorRgbPercent scrgb) {
            effect.addNewScrgbClr().set(scrgb.getXmlObject());
        } else if (color instanceof XDDFColorRgbBinary srgb) {
            effect.addNewSrgbClr().set(srgb.getXmlObject());
        } else if (color instanceof XDDFColorSystemDefined sys) {
            effect.addNewSysClr().set(sys.getXmlObject());
        }
    }

    public void clearColors() {
        while (effect.sizeOfHslClrArray() > 0) {
            effect.removeHslClr(0);
        }
        while (effect.sizeOfPrstClrArray() > 0) {
            effect.removePrstClr(0);
        }
        while (effect.sizeOfSchemeClrArray() > 0) {
            effect.removeSchemeClr(0);
        }
        while (effect.sizeOfScrgbClrArray() > 0) {
            effect.removeScrgbClr(0);
        }
        while (effect.sizeOfSrgbClrArray() > 0) {
            effect.removeSrgbClr(0);
        }
        while (effect.sizeOfSysClrArray() > 0) {
            effect.removeSysClr(0);
        }
    }
}
