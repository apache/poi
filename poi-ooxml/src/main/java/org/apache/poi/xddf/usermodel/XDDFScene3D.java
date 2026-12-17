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
import org.openxmlformats.schemas.drawingml.x2006.main.CTScene3D;

@Beta
public class XDDFScene3D {
    private CTScene3D scene;

    protected XDDFScene3D(CTScene3D scene) {
        this.scene = scene;
    }

    /**
     * @since 6.1.0
     */
    @Internal
    public static XDDFScene3D of(CTScene3D scene) {
        return scene == null ? null : new XDDFScene3D(scene);
    }

    @Internal
    public CTScene3D getXmlObject() {
        return scene;
    }

    /**
     * @since 6.1.0
     */
    public PresetCameraType getCameraPreset() {
        if (scene.getCamera() == null || scene.getCamera().getPrst() == null) {
            return null;
        } else {
            return PresetCameraType.valueOf(scene.getCamera().getPrst());
        }
    }

    /**
     * @since 6.1.0
     */
    public void setCameraPreset(PresetCameraType preset) {
        if (scene.getCamera() == null) {
            scene.addNewCamera().setPrst(preset.underlying);
        } else {
            scene.getCamera().setPrst(preset.underlying);
        }
    }

    /**
     * @since 6.1.0
     */
    public LightRigDirection getLightRigDirection() {
        if (scene.getLightRig() == null || scene.getLightRig().getDir() == null) {
            return null;
        } else {
            return LightRigDirection.valueOf(scene.getLightRig().getDir());
        }
    }

    /**
     * @since 6.1.0
     */
    public void setLightRigDirection(LightRigDirection direction) {
        if (scene.getLightRig() == null) {
            scene.addNewLightRig().setDir(direction.underlying);
        } else {
            scene.getLightRig().setDir(direction.underlying);
        }
    }

    /**
     * @since 6.1.0
     */
    public LightRigType getLightRigType() {
        if (scene.getLightRig() == null || scene.getLightRig().getRig() == null) {
            return null;
        } else {
            return LightRigType.valueOf(scene.getLightRig().getRig());
        }
    }

    /**
     * @since 6.1.0
     */
    public void setLightRigType(LightRigType type) {
        if (scene.getLightRig() == null) {
            scene.addNewLightRig().setRig(type.underlying);
        } else {
            scene.getLightRig().setRig(type.underlying);
        }
    }
}
