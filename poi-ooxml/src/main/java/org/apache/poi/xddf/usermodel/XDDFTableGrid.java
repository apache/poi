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
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableGrid;

/**
 * The grid of a DrawingML table, holding the column definitions.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFTableGrid {
    private final CTTableGrid grid;

    @Internal
    public XDDFTableGrid(CTTableGrid grid) {
        this.grid = grid;
    }

    @Internal
    public static XDDFTableGrid of(CTTableGrid grid) {
        return grid == null ? null : new XDDFTableGrid(grid);
    }

    @Internal
    public CTTableGrid getXmlObject() {
        return grid;
    }

    public int getColumnCount() {
        return grid.sizeOfGridColArray();
    }

    /**
     * @param idx the column index (0-based)
     * @return the column width in EMUs
     */
    public long getColumnWidth(int idx) {
        return POIXMLUnits.parseLength(grid.getGridColArray(idx).xgetW());
    }

    /**
     * @param idx the column index (0-based)
     * @param width the column width in EMUs
     */
    public void setColumnWidth(int idx, long width) {
        grid.getGridColArray(idx).setW(width);
    }

    /**
     * Appends a column.
     *
     * @param width the column width in EMUs
     */
    public void addColumn(long width) {
        grid.addNewGridCol().setW(width);
    }

    /**
     * Inserts a column at the given index.
     *
     * @param idx the column index (0-based)
     * @param width the column width in EMUs
     */
    public void insertColumn(int idx, long width) {
        grid.insertNewGridCol(idx).setW(width);
    }

    /**
     * Removes the column at the given index.
     *
     * @param idx the column index (0-based)
     */
    public void removeColumn(int idx) {
        grid.removeGridCol(idx);
    }
}
