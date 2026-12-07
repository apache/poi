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
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableProperties;

/**
 * The properties of a DrawingML table.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFTableProperties {
    private final CTTableProperties props;

    @Internal
    public XDDFTableProperties(CTTableProperties props) {
        this.props = props;
    }

    @Internal
    public static XDDFTableProperties of(CTTableProperties props) {
        return props == null ? null : new XDDFTableProperties(props);
    }

    @Internal
    public CTTableProperties getXmlObject() {
        return props;
    }

    /**
     * @return the id of the assigned table style or null if none is set
     */
    public String getTableStyleId() {
        return props.isSetTableStyleId() ? props.getTableStyleId() : null;
    }

    public void setTableStyleId(String styleId) {
        if (styleId == null) {
            if (props.isSetTableStyleId()) {
                props.unsetTableStyleId();
            }
        } else {
            props.setTableStyleId(styleId);
        }
    }

    /**
     * @return the inline table style or null if none is set
     */
    public XDDFTableStyle getTableStyle() {
        return props.isSetTableStyle() ? new XDDFTableStyle(props.getTableStyle()) : null;
    }

    public XDDFTableStyle getOrCreateTableStyle() {
        return new XDDFTableStyle(props.isSetTableStyle() ? props.getTableStyle() : props.addNewTableStyle());
    }

    public XDDFFillProperties getFillProperties() {
        return XDDFFillChoice.get(props);
    }

    public void setFillProperties(XDDFFillProperties properties) {
        XDDFFillChoice.set(props, properties);
    }

    public Boolean getRtl() {
        return props.isSetRtl() ? props.getRtl() : null;
    }

    public void setRtl(Boolean rtl) {
        if (rtl == null) {
            if (props.isSetRtl()) {
                props.unsetRtl();
            }
        } else {
            props.setRtl(rtl);
        }
    }

    public Boolean getFirstRow() {
        return props.isSetFirstRow() ? props.getFirstRow() : null;
    }

    public void setFirstRow(Boolean firstRow) {
        if (firstRow == null) {
            if (props.isSetFirstRow()) {
                props.unsetFirstRow();
            }
        } else {
            props.setFirstRow(firstRow);
        }
    }

    public Boolean getFirstCol() {
        return props.isSetFirstCol() ? props.getFirstCol() : null;
    }

    public void setFirstCol(Boolean firstCol) {
        if (firstCol == null) {
            if (props.isSetFirstCol()) {
                props.unsetFirstCol();
            }
        } else {
            props.setFirstCol(firstCol);
        }
    }

    public Boolean getLastRow() {
        return props.isSetLastRow() ? props.getLastRow() : null;
    }

    public void setLastRow(Boolean lastRow) {
        if (lastRow == null) {
            if (props.isSetLastRow()) {
                props.unsetLastRow();
            }
        } else {
            props.setLastRow(lastRow);
        }
    }

    public Boolean getLastCol() {
        return props.isSetLastCol() ? props.getLastCol() : null;
    }

    public void setLastCol(Boolean lastCol) {
        if (lastCol == null) {
            if (props.isSetLastCol()) {
                props.unsetLastCol();
            }
        } else {
            props.setLastCol(lastCol);
        }
    }

    public Boolean getBandRow() {
        return props.isSetBandRow() ? props.getBandRow() : null;
    }

    public void setBandRow(Boolean bandRow) {
        if (bandRow == null) {
            if (props.isSetBandRow()) {
                props.unsetBandRow();
            }
        } else {
            props.setBandRow(bandRow);
        }
    }

    public Boolean getBandCol() {
        return props.isSetBandCol() ? props.getBandCol() : null;
    }

    public void setBandCol(Boolean bandCol) {
        if (bandCol == null) {
            if (props.isSetBandCol()) {
                props.unsetBandCol();
            }
        } else {
            props.setBandCol(bandCol);
        }
    }
}
