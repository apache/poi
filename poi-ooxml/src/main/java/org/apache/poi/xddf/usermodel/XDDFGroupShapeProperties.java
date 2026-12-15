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
import org.openxmlformats.schemas.drawingml.x2006.main.CTGroupShapeProperties;

/**
 * The shape properties of a group shape.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFGroupShapeProperties {
    private final CTGroupShapeProperties props;

    public XDDFGroupShapeProperties() {
        this(CTGroupShapeProperties.Factory.newInstance());
    }

    @Internal
    public XDDFGroupShapeProperties(CTGroupShapeProperties properties) {
        this.props = properties;
    }

    @Internal
    public CTGroupShapeProperties getXmlObject() {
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

    public XDDFGroupTransform2D getGroupTransform2D() {
        if (props.isSetXfrm()) {
            return new XDDFGroupTransform2D(props.getXfrm());
        } else {
            return null;
        }
    }

    public XDDFGroupTransform2D getOrCreateGroupTransform2D() {
        if (!props.isSetXfrm()) {
            props.addNewXfrm();
        }
        return new XDDFGroupTransform2D(props.getXfrm());
    }

    public void setGroupTransform2D(XDDFGroupTransform2D transform) {
        if (transform == null) {
            if (props.isSetXfrm()) {
                props.unsetXfrm();
            }
        } else {
            props.setXfrm(transform.getXmlObject());
        }
    }

    public XDDFEffectContainer getEffectContainer() {
        if (props.isSetEffectDag()) {
            return new XDDFEffectContainer(props.getEffectDag());
        } else {
            return null;
        }
    }

    public XDDFEffectContainer getOrCreateEffectContainer() {
        if (!props.isSetEffectDag()) {
            unsetEffectList();
            props.addNewEffectDag();
        }
        return new XDDFEffectContainer(props.getEffectDag());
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

    public XDDFEffectList getEffectList() {
        if (props.isSetEffectLst()) {
            return new XDDFEffectList(props.getEffectLst());
        } else {
            return null;
        }
    }

    public XDDFEffectList getOrCreateEffectList() {
        if (!props.isSetEffectLst()) {
            unsetEffectContainer();
            props.addNewEffectLst();
        }
        return new XDDFEffectList(props.getEffectLst());
    }

    public void setEffectList(XDDFEffectList list) {
        if (list == null) {
            if (props.isSetEffectLst()) {
                props.unsetEffectLst();
            }
        } else {
            props.setEffectLst(list.getXmlObject());
        }
    }

    public XDDFExtensionList getExtensionList() {
        if (props.isSetExtLst()) {
            return new XDDFExtensionList(props.getExtLst());
        } else {
            return null;
        }
    }

    public XDDFExtensionList getOrCreateExtensionList() {
        if (!props.isSetExtLst()) {
            props.addNewExtLst();
        }
        return new XDDFExtensionList(props.getExtLst());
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

    public XDDFScene3D getOrCreateScene3D() {
        if (!props.isSetScene3D()) {
            props.addNewScene3D();
        }
        return new XDDFScene3D(props.getScene3D());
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
}
