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
import org.openxmlformats.schemas.drawingml.x2006.main.CTShape3D;

@Beta
public class XDDFShape3D {
    private CTShape3D shape;

    protected XDDFShape3D(CTShape3D shape) {
        this.shape = shape;
    }

    /**
     * @since 6.1.0
     */
    @Internal
    public static XDDFShape3D of(CTShape3D shape) {
        return shape == null ? null : new XDDFShape3D(shape);
    }

    @Internal
    public CTShape3D getXmlObject() {
        return shape;
    }

    /**
     * @since 6.1.0
     */
    public PresetMaterialType getPresetMaterial() {
        if (shape.isSetPrstMaterial()) {
            return PresetMaterialType.valueOf(shape.getPrstMaterial());
        } else {
            return null;
        }
    }

    /**
     * @since 6.1.0
     */
    public void setPresetMaterial(PresetMaterialType material) {
        if (material == null) {
            if (shape.isSetPrstMaterial()) {
                shape.unsetPrstMaterial();
            }
        } else {
            shape.setPrstMaterial(material.underlying);
        }
    }

    /**
     * @since 6.1.0
     */
    public BevelPresetType getBottomBevelPreset() {
        if (shape.isSetBevelB() && shape.getBevelB().isSetPrst()) {
            return BevelPresetType.valueOf(shape.getBevelB().getPrst());
        } else {
            return null;
        }
    }

    /**
     * @since 6.1.0
     */
    public void setBottomBevelPreset(BevelPresetType bevel) {
        if (bevel == null) {
            if (shape.isSetBevelB()) {
                shape.unsetBevelB();
            }
        } else if (shape.isSetBevelB()) {
            shape.getBevelB().setPrst(bevel.underlying);
        } else {
            shape.addNewBevelB().setPrst(bevel.underlying);
        }
    }

    /**
     * @since 6.1.0
     */
    public BevelPresetType getTopBevelPreset() {
        if (shape.isSetBevelT() && shape.getBevelT().isSetPrst()) {
            return BevelPresetType.valueOf(shape.getBevelT().getPrst());
        } else {
            return null;
        }
    }

    /**
     * @since 6.1.0
     */
    public void setTopBevelPreset(BevelPresetType bevel) {
        if (bevel == null) {
            if (shape.isSetBevelT()) {
                shape.unsetBevelT();
            }
        } else if (shape.isSetBevelT()) {
            shape.getBevelT().setPrst(bevel.underlying);
        } else {
            shape.addNewBevelT().setPrst(bevel.underlying);
        }
    }
}
