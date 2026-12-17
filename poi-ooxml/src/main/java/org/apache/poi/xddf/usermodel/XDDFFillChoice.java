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

import org.openxmlformats.schemas.drawingml.x2006.main.CTBlipFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTFillOverlayEffect;
import org.openxmlformats.schemas.drawingml.x2006.main.CTFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGradientFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGroupFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGroupShapeProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTNoFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPatternFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTShapeProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTSolidColorFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableCellProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableProperties;
import org.apache.xmlbeans.XmlObject;

/**
 * Internal helper for schema types that contain an EG_FillProperties choice group directly.
 *
 * @since 6.1.0
 */
final class XDDFFillChoice {
    private XDDFFillChoice() {
    }

    static XDDFFillProperties get(CTShapeProperties props) {
        if (props.isSetGradFill()) {
            return new XDDFGradientFillProperties(props.getGradFill());
        } else if (props.isSetGrpFill()) {
            return new XDDFGroupFillProperties(props.getGrpFill());
        } else if (props.isSetNoFill()) {
            return new XDDFNoFillProperties(props.getNoFill());
        } else if (props.isSetPattFill()) {
            return new XDDFPatternFillProperties(props.getPattFill());
        } else if (props.isSetBlipFill()) {
            return new XDDFPictureFillProperties(props.getBlipFill());
        } else if (props.isSetSolidFill()) {
            return new XDDFSolidFillProperties(props.getSolidFill());
        } else {
            return null;
        }
    }

    static void set(CTShapeProperties props, XDDFFillProperties properties) {
        // copy before unsetting: the unset disconnects the object if it is the current fill
        XmlObject xml = properties == null ? null : properties.getXmlObject().copy();
        if (props.isSetBlipFill()) {
            props.unsetBlipFill();
        }
        if (props.isSetGradFill()) {
            props.unsetGradFill();
        }
        if (props.isSetGrpFill()) {
            props.unsetGrpFill();
        }
        if (props.isSetNoFill()) {
            props.unsetNoFill();
        }
        if (props.isSetPattFill()) {
            props.unsetPattFill();
        }
        if (props.isSetSolidFill()) {
            props.unsetSolidFill();
        }
        if (properties == null) {
            return;
        }
        if (properties instanceof XDDFGradientFillProperties) {
            props.setGradFill((CTGradientFillProperties) xml);
        } else if (properties instanceof XDDFGroupFillProperties) {
            props.setGrpFill((CTGroupFillProperties) xml);
        } else if (properties instanceof XDDFNoFillProperties) {
            props.setNoFill((CTNoFillProperties) xml);
        } else if (properties instanceof XDDFPatternFillProperties) {
            props.setPattFill((CTPatternFillProperties) xml);
        } else if (properties instanceof XDDFPictureFillProperties) {
            props.setBlipFill((CTBlipFillProperties) xml);
        } else if (properties instanceof XDDFSolidFillProperties) {
            props.setSolidFill((CTSolidColorFillProperties) xml);
        }
    }

    static XDDFFillProperties get(CTGroupShapeProperties props) {
        if (props.isSetGradFill()) {
            return new XDDFGradientFillProperties(props.getGradFill());
        } else if (props.isSetGrpFill()) {
            return new XDDFGroupFillProperties(props.getGrpFill());
        } else if (props.isSetNoFill()) {
            return new XDDFNoFillProperties(props.getNoFill());
        } else if (props.isSetPattFill()) {
            return new XDDFPatternFillProperties(props.getPattFill());
        } else if (props.isSetBlipFill()) {
            return new XDDFPictureFillProperties(props.getBlipFill());
        } else if (props.isSetSolidFill()) {
            return new XDDFSolidFillProperties(props.getSolidFill());
        } else {
            return null;
        }
    }

    static void set(CTGroupShapeProperties props, XDDFFillProperties properties) {
        // copy before unsetting: the unset disconnects the object if it is the current fill
        XmlObject xml = properties == null ? null : properties.getXmlObject().copy();
        if (props.isSetBlipFill()) {
            props.unsetBlipFill();
        }
        if (props.isSetGradFill()) {
            props.unsetGradFill();
        }
        if (props.isSetGrpFill()) {
            props.unsetGrpFill();
        }
        if (props.isSetNoFill()) {
            props.unsetNoFill();
        }
        if (props.isSetPattFill()) {
            props.unsetPattFill();
        }
        if (props.isSetSolidFill()) {
            props.unsetSolidFill();
        }
        if (properties == null) {
            return;
        }
        if (properties instanceof XDDFGradientFillProperties) {
            props.setGradFill((CTGradientFillProperties) xml);
        } else if (properties instanceof XDDFGroupFillProperties) {
            props.setGrpFill((CTGroupFillProperties) xml);
        } else if (properties instanceof XDDFNoFillProperties) {
            props.setNoFill((CTNoFillProperties) xml);
        } else if (properties instanceof XDDFPatternFillProperties) {
            props.setPattFill((CTPatternFillProperties) xml);
        } else if (properties instanceof XDDFPictureFillProperties) {
            props.setBlipFill((CTBlipFillProperties) xml);
        } else if (properties instanceof XDDFSolidFillProperties) {
            props.setSolidFill((CTSolidColorFillProperties) xml);
        }
    }

    static XDDFFillProperties get(CTFillOverlayEffect effect) {
        if (effect.isSetGradFill()) {
            return new XDDFGradientFillProperties(effect.getGradFill());
        } else if (effect.isSetGrpFill()) {
            return new XDDFGroupFillProperties(effect.getGrpFill());
        } else if (effect.isSetNoFill()) {
            return new XDDFNoFillProperties(effect.getNoFill());
        } else if (effect.isSetPattFill()) {
            return new XDDFPatternFillProperties(effect.getPattFill());
        } else if (effect.isSetBlipFill()) {
            return new XDDFPictureFillProperties(effect.getBlipFill());
        } else if (effect.isSetSolidFill()) {
            return new XDDFSolidFillProperties(effect.getSolidFill());
        } else {
            return null;
        }
    }

    static void set(CTFillOverlayEffect effect, XDDFFillProperties properties) {
        // copy before unsetting: the unset disconnects the object if it is the current fill
        XmlObject xml = properties == null ? null : properties.getXmlObject().copy();
        if (effect.isSetBlipFill()) {
            effect.unsetBlipFill();
        }
        if (effect.isSetGradFill()) {
            effect.unsetGradFill();
        }
        if (effect.isSetGrpFill()) {
            effect.unsetGrpFill();
        }
        if (effect.isSetNoFill()) {
            effect.unsetNoFill();
        }
        if (effect.isSetPattFill()) {
            effect.unsetPattFill();
        }
        if (effect.isSetSolidFill()) {
            effect.unsetSolidFill();
        }
        if (properties == null) {
            return;
        }
        if (properties instanceof XDDFGradientFillProperties) {
            effect.setGradFill((CTGradientFillProperties) xml);
        } else if (properties instanceof XDDFGroupFillProperties) {
            effect.setGrpFill((CTGroupFillProperties) xml);
        } else if (properties instanceof XDDFNoFillProperties) {
            effect.setNoFill((CTNoFillProperties) xml);
        } else if (properties instanceof XDDFPatternFillProperties) {
            effect.setPattFill((CTPatternFillProperties) xml);
        } else if (properties instanceof XDDFPictureFillProperties) {
            effect.setBlipFill((CTBlipFillProperties) xml);
        } else if (properties instanceof XDDFSolidFillProperties) {
            effect.setSolidFill((CTSolidColorFillProperties) xml);
        }
    }

    static XDDFFillProperties get(CTTableProperties props) {
        if (props.isSetGradFill()) {
            return new XDDFGradientFillProperties(props.getGradFill());
        } else if (props.isSetGrpFill()) {
            return new XDDFGroupFillProperties(props.getGrpFill());
        } else if (props.isSetNoFill()) {
            return new XDDFNoFillProperties(props.getNoFill());
        } else if (props.isSetPattFill()) {
            return new XDDFPatternFillProperties(props.getPattFill());
        } else if (props.isSetBlipFill()) {
            return new XDDFPictureFillProperties(props.getBlipFill());
        } else if (props.isSetSolidFill()) {
            return new XDDFSolidFillProperties(props.getSolidFill());
        } else {
            return null;
        }
    }

    static void set(CTTableProperties props, XDDFFillProperties properties) {
        // copy before unsetting: the unset disconnects the object if it is the current fill
        XmlObject xml = properties == null ? null : properties.getXmlObject().copy();
        if (props.isSetBlipFill()) {
            props.unsetBlipFill();
        }
        if (props.isSetGradFill()) {
            props.unsetGradFill();
        }
        if (props.isSetGrpFill()) {
            props.unsetGrpFill();
        }
        if (props.isSetNoFill()) {
            props.unsetNoFill();
        }
        if (props.isSetPattFill()) {
            props.unsetPattFill();
        }
        if (props.isSetSolidFill()) {
            props.unsetSolidFill();
        }
        if (properties == null) {
            return;
        }
        if (properties instanceof XDDFGradientFillProperties) {
            props.setGradFill((CTGradientFillProperties) xml);
        } else if (properties instanceof XDDFGroupFillProperties) {
            props.setGrpFill((CTGroupFillProperties) xml);
        } else if (properties instanceof XDDFNoFillProperties) {
            props.setNoFill((CTNoFillProperties) xml);
        } else if (properties instanceof XDDFPatternFillProperties) {
            props.setPattFill((CTPatternFillProperties) xml);
        } else if (properties instanceof XDDFPictureFillProperties) {
            props.setBlipFill((CTBlipFillProperties) xml);
        } else if (properties instanceof XDDFSolidFillProperties) {
            props.setSolidFill((CTSolidColorFillProperties) xml);
        }
    }

    static XDDFFillProperties get(CTTableCellProperties props) {
        if (props.isSetGradFill()) {
            return new XDDFGradientFillProperties(props.getGradFill());
        } else if (props.isSetGrpFill()) {
            return new XDDFGroupFillProperties(props.getGrpFill());
        } else if (props.isSetNoFill()) {
            return new XDDFNoFillProperties(props.getNoFill());
        } else if (props.isSetPattFill()) {
            return new XDDFPatternFillProperties(props.getPattFill());
        } else if (props.isSetBlipFill()) {
            return new XDDFPictureFillProperties(props.getBlipFill());
        } else if (props.isSetSolidFill()) {
            return new XDDFSolidFillProperties(props.getSolidFill());
        } else {
            return null;
        }
    }

    static void set(CTTableCellProperties props, XDDFFillProperties properties) {
        // copy before unsetting: the unset disconnects the object if it is the current fill
        XmlObject xml = properties == null ? null : properties.getXmlObject().copy();
        if (props.isSetBlipFill()) {
            props.unsetBlipFill();
        }
        if (props.isSetGradFill()) {
            props.unsetGradFill();
        }
        if (props.isSetGrpFill()) {
            props.unsetGrpFill();
        }
        if (props.isSetNoFill()) {
            props.unsetNoFill();
        }
        if (props.isSetPattFill()) {
            props.unsetPattFill();
        }
        if (props.isSetSolidFill()) {
            props.unsetSolidFill();
        }
        if (properties == null) {
            return;
        }
        if (properties instanceof XDDFGradientFillProperties) {
            props.setGradFill((CTGradientFillProperties) xml);
        } else if (properties instanceof XDDFGroupFillProperties) {
            props.setGrpFill((CTGroupFillProperties) xml);
        } else if (properties instanceof XDDFNoFillProperties) {
            props.setNoFill((CTNoFillProperties) xml);
        } else if (properties instanceof XDDFPatternFillProperties) {
            props.setPattFill((CTPatternFillProperties) xml);
        } else if (properties instanceof XDDFPictureFillProperties) {
            props.setBlipFill((CTBlipFillProperties) xml);
        } else if (properties instanceof XDDFSolidFillProperties) {
            props.setSolidFill((CTSolidColorFillProperties) xml);
        }
    }

    static XDDFFillProperties get(CTFillProperties props) {
        if (props.isSetGradFill()) {
            return new XDDFGradientFillProperties(props.getGradFill());
        } else if (props.isSetGrpFill()) {
            return new XDDFGroupFillProperties(props.getGrpFill());
        } else if (props.isSetNoFill()) {
            return new XDDFNoFillProperties(props.getNoFill());
        } else if (props.isSetPattFill()) {
            return new XDDFPatternFillProperties(props.getPattFill());
        } else if (props.isSetBlipFill()) {
            return new XDDFPictureFillProperties(props.getBlipFill());
        } else if (props.isSetSolidFill()) {
            return new XDDFSolidFillProperties(props.getSolidFill());
        } else {
            return null;
        }
    }

    static void set(CTFillProperties props, XDDFFillProperties properties) {
        // copy before unsetting: the unset disconnects the object if it is the current fill
        XmlObject xml = properties == null ? null : properties.getXmlObject().copy();
        if (props.isSetBlipFill()) {
            props.unsetBlipFill();
        }
        if (props.isSetGradFill()) {
            props.unsetGradFill();
        }
        if (props.isSetGrpFill()) {
            props.unsetGrpFill();
        }
        if (props.isSetNoFill()) {
            props.unsetNoFill();
        }
        if (props.isSetPattFill()) {
            props.unsetPattFill();
        }
        if (props.isSetSolidFill()) {
            props.unsetSolidFill();
        }
        if (properties == null) {
            return;
        }
        if (properties instanceof XDDFGradientFillProperties) {
            props.setGradFill((CTGradientFillProperties) xml);
        } else if (properties instanceof XDDFGroupFillProperties) {
            props.setGrpFill((CTGroupFillProperties) xml);
        } else if (properties instanceof XDDFNoFillProperties) {
            props.setNoFill((CTNoFillProperties) xml);
        } else if (properties instanceof XDDFPatternFillProperties) {
            props.setPattFill((CTPatternFillProperties) xml);
        } else if (properties instanceof XDDFPictureFillProperties) {
            props.setBlipFill((CTBlipFillProperties) xml);
        } else if (properties instanceof XDDFSolidFillProperties) {
            props.setSolidFill((CTSolidColorFillProperties) xml);
        }
    }
}
