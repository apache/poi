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
import org.openxmlformats.schemas.drawingml.x2006.main.CTTable;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableRow;

/**
 * A DrawingML table.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFTable {
    private final CTTable table;

    @Internal
    public XDDFTable(CTTable table) {
        this.table = table;
    }

    @Internal
    public static XDDFTable of(CTTable table) {
        return table == null ? null : new XDDFTable(table);
    }

    public static XDDFTable newInstance() {
        return new XDDFTable(CTTable.Factory.newInstance());
    }

    @Internal
    public CTTable getXmlObject() {
        return table;
    }

    public XDDFTableProperties getProperties() {
        return table.isSetTblPr() ? new XDDFTableProperties(table.getTblPr()) : null;
    }

    public XDDFTableProperties getOrCreateProperties() {
        return new XDDFTableProperties(table.isSetTblPr() ? table.getTblPr() : table.addNewTblPr());
    }

    public XDDFTableGrid getGrid() {
        return table.getTblGrid() == null ? null : new XDDFTableGrid(table.getTblGrid());
    }

    public XDDFTableGrid getOrCreateGrid() {
        return new XDDFTableGrid(table.getTblGrid() == null ? table.addNewTblGrid() : table.getTblGrid());
    }

    public int getRowCount() {
        return table.sizeOfTrArray();
    }

    public List<XDDFTableRow> getRows() {
        final int size = table.sizeOfTrArray();
        List<XDDFTableRow> rows = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            rows.add(new XDDFTableRow(table.getTrArray(i)));
        }
        return Collections.unmodifiableList(rows);
    }

    public XDDFTableRow getRow(int idx) {
        return new XDDFTableRow(table.getTrArray(idx));
    }

    public XDDFTableRow addRow() {
        return new XDDFTableRow(table.addNewTr());
    }

    public XDDFTableRow insertRow(int idx) {
        return new XDDFTableRow(table.insertNewTr(idx));
    }

    public void removeRow(int idx) {
        table.removeTr(idx);
    }
}
