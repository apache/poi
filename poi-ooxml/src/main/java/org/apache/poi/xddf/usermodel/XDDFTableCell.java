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
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableCell;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextBody;

/**
 * A cell of a DrawingML table.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFTableCell {
    private final CTTableCell cell;

    @Internal
    public XDDFTableCell(CTTableCell cell) {
        this.cell = cell;
    }

    @Internal
    public static XDDFTableCell of(CTTableCell cell) {
        return cell == null ? null : new XDDFTableCell(cell);
    }

    /**
     * Wraps the given object as a table cell, if it is one. This is useful
     * when only the generic xml object is available, e.g. during construction.
     *
     * @param cell the xml object to wrap
     * @return the wrapped cell or null if the object isn't a table cell
     */
    @Internal
    public static XDDFTableCell of(XmlObject cell) {
        return cell instanceof CTTableCell tableCell ? new XDDFTableCell(tableCell) : null;
    }

    public static XDDFTableCell newInstance() {
        return new XDDFTableCell(CTTableCell.Factory.newInstance());
    }

    @Internal
    public CTTableCell getXmlObject() {
        return cell;
    }

    @Internal
    public CTTextBody getTextBody() {
        return cell.getTxBody();
    }

    @Internal
    public void setTextBody(CTTextBody textBody) {
        cell.setTxBody(textBody);
    }

    public XDDFTableCellProperties getProperties() {
        return cell.isSetTcPr() ? new XDDFTableCellProperties(cell.getTcPr()) : null;
    }

    public XDDFTableCellProperties getOrCreateProperties() {
        return new XDDFTableCellProperties(cell.isSetTcPr() ? cell.getTcPr() : cell.addNewTcPr());
    }

    public int getRowSpan() {
        return cell.isSetRowSpan() ? cell.getRowSpan() : 1;
    }

    public void setRowSpan(int rowSpan) {
        cell.setRowSpan(rowSpan);
    }

    public void unsetRowSpan() {
        if (cell.isSetRowSpan()) {
            cell.unsetRowSpan();
        }
    }

    public int getGridSpan() {
        return cell.isSetGridSpan() ? cell.getGridSpan() : 1;
    }

    public void setGridSpan(int gridSpan) {
        cell.setGridSpan(gridSpan);
    }

    public void unsetGridSpan() {
        if (cell.isSetGridSpan()) {
            cell.unsetGridSpan();
        }
    }

    public boolean isHMerge() {
        return cell.isSetHMerge() && cell.getHMerge();
    }

    public void setHMerge(boolean merge) {
        if (merge) {
            cell.setHMerge(true);
        } else if (cell.isSetHMerge()) {
            cell.unsetHMerge();
        }
    }

    public boolean isVMerge() {
        return cell.isSetVMerge() && cell.getVMerge();
    }

    public void setVMerge(boolean merge) {
        if (merge) {
            cell.setVMerge(true);
        } else if (cell.isSetVMerge()) {
            cell.unsetVMerge();
        }
    }

    public String getId() {
        return cell.isSetId() ? cell.getId() : null;
    }

    public void setId(String id) {
        if (id == null) {
            if (cell.isSetId()) {
                cell.unsetId();
            }
        } else {
            cell.setId(id);
        }
    }
}
