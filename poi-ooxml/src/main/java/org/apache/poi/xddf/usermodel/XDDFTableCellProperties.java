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
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableCellProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.STTextAnchoringType;
import org.openxmlformats.schemas.drawingml.x2006.main.STTextVerticalType;

/**
 * The properties of a DrawingML table cell, i.e. margins, text alignment,
 * fill and borders.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFTableCellProperties {
    private final CTTableCellProperties props;

    @Internal
    public XDDFTableCellProperties(CTTableCellProperties props) {
        this.props = props;
    }

    @Internal
    public static XDDFTableCellProperties of(CTTableCellProperties props) {
        return props == null ? null : new XDDFTableCellProperties(props);
    }

    @Internal
    public CTTableCellProperties getXmlObject() {
        return props;
    }

    public Long getLeftMargin() {
        return props.isSetMarL() ? POIXMLUnits.parseLength(props.xgetMarL()) : null;
    }

    /**
     * @param margin the left margin in EMUs
     */
    public void setLeftMargin(long margin) {
        props.setMarL(margin);
    }

    public void unsetLeftMargin() {
        if (props.isSetMarL()) {
            props.unsetMarL();
        }
    }

    public Long getRightMargin() {
        return props.isSetMarR() ? POIXMLUnits.parseLength(props.xgetMarR()) : null;
    }

    /**
     * @param margin the right margin in EMUs
     */
    public void setRightMargin(long margin) {
        props.setMarR(margin);
    }

    public void unsetRightMargin() {
        if (props.isSetMarR()) {
            props.unsetMarR();
        }
    }

    public Long getTopMargin() {
        return props.isSetMarT() ? POIXMLUnits.parseLength(props.xgetMarT()) : null;
    }

    /**
     * @param margin the top margin in EMUs
     */
    public void setTopMargin(long margin) {
        props.setMarT(margin);
    }

    public void unsetTopMargin() {
        if (props.isSetMarT()) {
            props.unsetMarT();
        }
    }

    public Long getBottomMargin() {
        return props.isSetMarB() ? POIXMLUnits.parseLength(props.xgetMarB()) : null;
    }

    /**
     * @param margin the bottom margin in EMUs
     */
    public void setBottomMargin(long margin) {
        props.setMarB(margin);
    }

    public void unsetBottomMargin() {
        if (props.isSetMarB()) {
            props.unsetMarB();
        }
    }

    public STTextAnchoringType.Enum getAnchor() {
        return props.isSetAnchor() ? props.getAnchor() : null;
    }

    public void setAnchor(STTextAnchoringType.Enum anchor) {
        if (anchor == null) {
            if (props.isSetAnchor()) {
                props.unsetAnchor();
            }
        } else {
            props.setAnchor(anchor);
        }
    }

    public STTextVerticalType.Enum getTextDirection() {
        return props.isSetVert() ? props.getVert() : null;
    }

    public void setTextDirection(STTextVerticalType.Enum direction) {
        if (direction == null) {
            if (props.isSetVert()) {
                props.unsetVert();
            }
        } else {
            props.setVert(direction);
        }
    }

    public XDDFFillProperties getFillProperties() {
        return XDDFFillChoice.get(props);
    }

    public void setFillProperties(XDDFFillProperties properties) {
        XDDFFillChoice.set(props, properties);
    }

    public XDDFLineProperties getLeftLineProperties() {
        return props.isSetLnL() ? new XDDFLineProperties(props.getLnL()) : null;
    }

    public XDDFLineProperties getOrCreateLeftLineProperties() {
        return new XDDFLineProperties(props.isSetLnL() ? props.getLnL() : props.addNewLnL());
    }

    public void unsetLeftLineProperties() {
        if (props.isSetLnL()) {
            props.unsetLnL();
        }
    }

    public XDDFLineProperties getRightLineProperties() {
        return props.isSetLnR() ? new XDDFLineProperties(props.getLnR()) : null;
    }

    public XDDFLineProperties getOrCreateRightLineProperties() {
        return new XDDFLineProperties(props.isSetLnR() ? props.getLnR() : props.addNewLnR());
    }

    public void unsetRightLineProperties() {
        if (props.isSetLnR()) {
            props.unsetLnR();
        }
    }

    public XDDFLineProperties getTopLineProperties() {
        return props.isSetLnT() ? new XDDFLineProperties(props.getLnT()) : null;
    }

    public XDDFLineProperties getOrCreateTopLineProperties() {
        return new XDDFLineProperties(props.isSetLnT() ? props.getLnT() : props.addNewLnT());
    }

    public void unsetTopLineProperties() {
        if (props.isSetLnT()) {
            props.unsetLnT();
        }
    }

    public XDDFLineProperties getBottomLineProperties() {
        return props.isSetLnB() ? new XDDFLineProperties(props.getLnB()) : null;
    }

    public XDDFLineProperties getOrCreateBottomLineProperties() {
        return new XDDFLineProperties(props.isSetLnB() ? props.getLnB() : props.addNewLnB());
    }

    public void unsetBottomLineProperties() {
        if (props.isSetLnB()) {
            props.unsetLnB();
        }
    }
}
