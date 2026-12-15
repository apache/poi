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
import org.openxmlformats.schemas.drawingml.x2006.main.CTShapeProperties;

@Beta
public class XDDFShapeProperties {
    private CTShapeProperties props;

    public XDDFShapeProperties() {
        this(CTShapeProperties.Factory.newInstance());
    }

    @Internal
    public XDDFShapeProperties(CTShapeProperties properties) {
        this.props = properties;
    }

    @Internal
    public CTShapeProperties getXmlObject() {
        return props;
    }

    public BlackWhiteMode getBlackWhiteMode() {
        if (props.isSetBwMode()) {
            return BlackWhiteMode.valueOf(props.getBwMode());
        } else {
            return null;
        }
    }

    public void setBlackWhiteMode(BlackWhiteMode mode) {
        if (mode == null) {
            if (props.isSetBwMode()) {
                props.unsetBwMode();
            }
        } else {
            props.setBwMode(mode.underlying);
        }
    }

    public XDDFFillProperties getFillProperties() {
        return XDDFFillChoice.get(props);
    }

    public void setFillProperties(XDDFFillProperties properties) {
        XDDFFillChoice.set(props, properties);
    }

    public XDDFLineProperties getLineProperties() {
        if (props.isSetLn()) {
            return new XDDFLineProperties(props.getLn());
        } else {
            return null;
        }
    }

    public void setLineProperties(XDDFLineProperties properties) {
        if (properties == null) {
            if (props.isSetLn()) {
                props.unsetLn();
            }
        } else {
            props.setLn(properties.getXmlObject());
        }
    }

    public XDDFCustomGeometry2D getCustomGeometry2D() {
        if (props.isSetCustGeom()) {
            return new XDDFCustomGeometry2D(props.getCustGeom());
        } else {
            return null;
        }
    }

    public void setCustomGeometry2D(XDDFCustomGeometry2D geometry) {
        if (geometry == null) {
            if (props.isSetCustGeom()) {
                props.unsetCustGeom();
            }
        } else {
            unsetPresetGeometry2D();
            props.setCustGeom(geometry.getXmlObject());
        }
    }

    public XDDFPresetGeometry2D getPresetGeometry2D() {
        if (props.isSetPrstGeom()) {
            return new XDDFPresetGeometry2D(props.getPrstGeom());
        } else {
            return null;
        }
    }

    public void setPresetGeometry2D(XDDFPresetGeometry2D geometry) {
        if (geometry == null) {
            if (props.isSetPrstGeom()) {
                props.unsetPrstGeom();
            }
        } else {
            unsetCustomGeometry2D();
            props.setPrstGeom(geometry.getXmlObject());
        }
    }

    public XDDFEffectContainer getEffectContainer() {
        if (props.isSetEffectDag()) {
            return new XDDFEffectContainer(props.getEffectDag());
        } else {
            return null;
        }
    }

    public void setEffectContainer(XDDFEffectContainer container) {
        if (container == null) {
            if (props.isSetEffectDag()) {
                props.unsetEffectDag();
            }
        } else {
            unsetEffectList();
            props.setEffectDag(container.getXmlObject());
        }
    }

    public XDDFEffectList getEffectList() {
        if (props.isSetEffectLst()) {
            return new XDDFEffectList(props.getEffectLst());
        } else {
            return null;
        }
    }

    public void setEffectList(XDDFEffectList list) {
        if (list == null) {
            if (props.isSetEffectLst()) {
                props.unsetEffectLst();
            }
        } else {
            unsetEffectContainer();
            props.setEffectLst(list.getXmlObject());
        }
    }

    private void unsetEffectList() {
        if (props.isSetEffectLst()) {
            props.unsetEffectLst();
        }
    }

    private void unsetEffectContainer() {
        if (props.isSetEffectDag()) {
            props.unsetEffectDag();
        }
    }

    public XDDFExtensionList getExtensionList() {
        if (props.isSetExtLst()) {
            return new XDDFExtensionList(props.getExtLst());
        } else {
            return null;
        }
    }

    public void setExtensionList(XDDFExtensionList list) {
        if (list == null) {
            if (props.isSetExtLst()) {
                props.unsetExtLst();
            }
        } else {
            props.setExtLst(list.getXmlObject());
        }
    }

    public XDDFScene3D getScene3D() {
        if (props.isSetScene3D()) {
            return new XDDFScene3D(props.getScene3D());
        } else {
            return null;
        }
    }

    public void setScene3D(XDDFScene3D scene) {
        if (scene == null) {
            if (props.isSetScene3D()) {
                props.unsetScene3D();
            }
        } else {
            props.setScene3D(scene.getXmlObject());
        }
    }

    public XDDFShape3D getShape3D() {
        if (props.isSetSp3D()) {
            return new XDDFShape3D(props.getSp3D());
        } else {
            return null;
        }
    }

    public void setShape3D(XDDFShape3D shape) {
        if (shape == null) {
            if (props.isSetSp3D()) {
                props.unsetSp3D();
            }
        } else {
            props.setSp3D(shape.getXmlObject());
        }
    }

    public XDDFTransform2D getTransform2D() {
        if (props.isSetXfrm()) {
            return new XDDFTransform2D(props.getXfrm());
        } else {
            return null;
        }
    }

    public void setTransform2D(XDDFTransform2D transform) {
        if (transform == null) {
            if (props.isSetXfrm()) {
                props.unsetXfrm();
            }
        } else {
            props.setXfrm(transform.getXmlObject());
        }
    }

    /**
     * @since 6.1.0
     */
    public XDDFLineProperties getOrCreateLineProperties() {
        if (!props.isSetLn()) {
            props.addNewLn();
        }
        return new XDDFLineProperties(props.getLn());
    }

    /**
     * @since 6.1.0
     */
    public XDDFCustomGeometry2D getOrCreateCustomGeometry2D() {
        if (!props.isSetCustGeom()) {
            unsetPresetGeometry2D();
            props.addNewCustGeom();
        }
        return new XDDFCustomGeometry2D(props.getCustGeom());
    }

    /**
     * @since 6.1.0
     */
    public XDDFPresetGeometry2D getOrCreatePresetGeometry2D() {
        if (!props.isSetPrstGeom()) {
            unsetCustomGeometry2D();
            props.addNewPrstGeom();
        }
        return new XDDFPresetGeometry2D(props.getPrstGeom());
    }

    private void unsetCustomGeometry2D() {
        if (props.isSetCustGeom()) {
            props.unsetCustGeom();
        }
    }

    private void unsetPresetGeometry2D() {
        if (props.isSetPrstGeom()) {
            props.unsetPrstGeom();
        }
    }

    /**
     * @since 6.1.0
     */
    public XDDFEffectContainer getOrCreateEffectContainer() {
        if (!props.isSetEffectDag()) {
            unsetEffectList();
            props.addNewEffectDag();
        }
        return new XDDFEffectContainer(props.getEffectDag());
    }

    /**
     * @since 6.1.0
     */
    public XDDFEffectList getOrCreateEffectList() {
        if (!props.isSetEffectLst()) {
            unsetEffectContainer();
            props.addNewEffectLst();
        }
        return new XDDFEffectList(props.getEffectLst());
    }

    /**
     * @since 6.1.0
     */
    public XDDFExtensionList getOrCreateExtensionList() {
        if (!props.isSetExtLst()) {
            props.addNewExtLst();
        }
        return new XDDFExtensionList(props.getExtLst());
    }

    /**
     * @since 6.1.0
     */
    public XDDFScene3D getOrCreateScene3D() {
        if (!props.isSetScene3D()) {
            props.addNewScene3D();
        }
        return new XDDFScene3D(props.getScene3D());
    }

    /**
     * @since 6.1.0
     */
    public XDDFShape3D getOrCreateShape3D() {
        if (!props.isSetSp3D()) {
            props.addNewSp3D();
        }
        return new XDDFShape3D(props.getSp3D());
    }

    /**
     * @since 6.1.0
     */
    public XDDFTransform2D getOrCreateTransform2D() {
        if (!props.isSetXfrm()) {
            props.addNewXfrm();
        }
        return new XDDFTransform2D(props.getXfrm());
    }

    @Override
    public String toString() {
        return props.toString();
    }
}
