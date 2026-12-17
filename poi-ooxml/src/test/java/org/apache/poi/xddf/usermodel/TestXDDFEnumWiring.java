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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTBlip;
import org.openxmlformats.schemas.drawingml.x2006.main.CTEffectContainer;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTScene3D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTShape3D;

class TestXDDFEnumWiring {
    @Test
    void testPictureCompression() {
        XDDFPicture picture = new XDDFPicture(CTBlip.Factory.newInstance());
        assertNull(picture.getCompression());

        picture.setCompression(BlipCompression.HQ_PRINT);
        assertEquals(BlipCompression.HQ_PRINT, picture.getCompression());

        picture.setCompression(null);
        assertNull(picture.getCompression());
    }

    @Test
    void testEffectContainerType() {
        XDDFEffectContainer container = new XDDFEffectContainer(CTEffectContainer.Factory.newInstance());
        assertNull(container.getType());

        container.setType(EffectContainerType.SIBLING);
        assertEquals(EffectContainerType.SIBLING, container.getType());

        container.setType(null);
        assertNull(container.getType());
    }

    @Test
    void testPathFillMode() {
        XDDFPath path = new XDDFPath(CTPath2D.Factory.newInstance());
        assertNull(path.getFill());

        path.setFill(PathFillMode.LIGHTEN_LESS);
        assertEquals(PathFillMode.LIGHTEN_LESS, path.getFill());

        path.setFill(null);
        assertNull(path.getFill());
    }

    @Test
    void testShape3DProperties() {
        XDDFShape3D shape = new XDDFShape3D(CTShape3D.Factory.newInstance());
        assertNull(shape.getPresetMaterial());
        assertNull(shape.getTopBevelPreset());
        assertNull(shape.getBottomBevelPreset());

        shape.setPresetMaterial(PresetMaterialType.SOFT_METAL);
        shape.setTopBevelPreset(BevelPresetType.CIRCLE);
        shape.setBottomBevelPreset(BevelPresetType.ART_DECO);
        assertEquals(PresetMaterialType.SOFT_METAL, shape.getPresetMaterial());
        assertEquals(BevelPresetType.CIRCLE, shape.getTopBevelPreset());
        assertEquals(BevelPresetType.ART_DECO, shape.getBottomBevelPreset());

        shape.setPresetMaterial(null);
        shape.setTopBevelPreset(null);
        shape.setBottomBevelPreset(null);
        assertNull(shape.getPresetMaterial());
        assertNull(shape.getTopBevelPreset());
        assertNull(shape.getBottomBevelPreset());
    }

    @Test
    void testScene3DProperties() {
        XDDFScene3D scene = new XDDFScene3D(CTScene3D.Factory.newInstance());
        assertNull(scene.getCameraPreset());
        assertNull(scene.getLightRigDirection());
        assertNull(scene.getLightRigType());

        scene.setCameraPreset(PresetCameraType.ISOMETRIC_TOP_UP);
        scene.setLightRigDirection(LightRigDirection.TOP_LEFT);
        scene.setLightRigType(LightRigType.THREE_POINT);
        assertEquals(PresetCameraType.ISOMETRIC_TOP_UP, scene.getCameraPreset());
        assertEquals(LightRigDirection.TOP_LEFT, scene.getLightRigDirection());
        assertEquals(LightRigType.THREE_POINT, scene.getLightRigType());

        scene.setCameraPreset(PresetCameraType.PERSPECTIVE_FRONT);
        scene.setLightRigDirection(LightRigDirection.BOTTOM_RIGHT);
        scene.setLightRigType(LightRigType.TWO_POINT);
        assertEquals(PresetCameraType.PERSPECTIVE_FRONT, scene.getCameraPreset());
        assertEquals(LightRigDirection.BOTTOM_RIGHT, scene.getLightRigDirection());
        assertEquals(LightRigType.TWO_POINT, scene.getLightRigType());
    }
}
