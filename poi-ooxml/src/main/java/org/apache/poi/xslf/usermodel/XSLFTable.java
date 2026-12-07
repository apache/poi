/*
 *  ====================================================================
 *    Licensed to the Apache Software Foundation (ASF) under one or more
 *    contributor license agreements.  See the NOTICE file distributed with
 *    this work for additional information regarding copyright ownership.
 *    The ASF licenses this file to You under the Apache License, Version 2.0
 *    (the "License"); you may not use this file except in compliance with
 *    the License.  You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 * ====================================================================
 */

package org.apache.poi.xslf.usermodel;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

import javax.xml.namespace.QName;

import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.sl.draw.DrawFactory;
import org.apache.poi.sl.draw.DrawTableShape;
import org.apache.poi.sl.draw.DrawTextShape;
import org.apache.poi.sl.usermodel.TableShape;
import org.apache.poi.util.Internal;
import org.apache.poi.util.Units;
import org.apache.poi.xddf.usermodel.XDDFGraphicalObject;
import org.apache.poi.xddf.usermodel.XDDFGraphicalObjectData;
import org.apache.poi.xddf.usermodel.XDDFTable;
import org.apache.poi.xddf.usermodel.XDDFTableGrid;
import org.apache.poi.xddf.usermodel.XDDFTableProperties;
import org.apache.poi.xddf.usermodel.XDDFTableRow;
import org.apache.poi.xddf.usermodel.text.XDDFTextBody;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlObject;
import org.apache.xmlbeans.impl.values.XmlAnyTypeImpl;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTable;
import org.openxmlformats.schemas.presentationml.x2006.main.CTGraphicalObjectFrame;
import org.openxmlformats.schemas.presentationml.x2006.main.CTGraphicalObjectFrameNonVisual;

/**
 * Represents a table in a .pptx presentation
 */
public class XSLFTable extends XSLFGraphicFrame implements Iterable<XSLFTableRow>,
    TableShape<XSLFShape,XSLFTextParagraph> {
    /* package */ static final String TABLE_URI = "http://schemas.openxmlformats.org/drawingml/2006/table";
    private static final Logger LOG = PoiLogManager.getLogger(XSLFTable.class);

    private final XDDFTable _table;
    private final List<XSLFTableRow> _rows;

    /*package*/ XSLFTable(CTGraphicalObjectFrame shape, XSLFSheet sheet){
        super(shape, sheet);

        XDDFGraphicalObjectData god = XDDFGraphicalObject.of(shape.getGraphic()).getGraphicData();
        try (XmlCursor xc = god.getXmlObject().newCursor()) {
            if (!xc.toChild(XSLFRelation.NS_DRAWINGML, "tbl")) {
                throw new IllegalStateException("a:tbl element was not found in\n " + god.getXmlObject());
            }

            XmlObject xo = xc.getObject();
            // Pesky XmlBeans bug - see Bugzilla #49934
            // it never happens when using poi-ooxml-full jar but may happen with the abridged poi-ooxml-lite jar
            if (xo instanceof XmlAnyTypeImpl){
                String errStr =
                    "Schemas (*.xsb) for CTTable can't be loaded - usually this happens when OSGI " +
                    "loading is used and the thread context classloader has no reference to " +
                    "the xmlbeans classes"
                ;
                throw new IllegalStateException(errStr);
            }
            _table = new XDDFTable((CTTable)xo);
        }

        _rows = new ArrayList<>(_table.getRowCount());
        for(XDDFTableRow row : _table.getRows()) {
            _rows.add(new XSLFTableRow(row, this));
        }
        updateRowColIndexes();
    }

    @Override
    public XSLFTableCell getCell(int row, int col) {
        if (row < 0 || _rows.size() <= row) {
            return null;
        }
        XSLFTableRow r = _rows.get(row);
        if (r == null) {
            // empty row
            return null;
        }
        List<XSLFTableCell> cells = r.getCells();
        if (col < 0 || cells.size() <= col) {
            return null;
        }
        // cell can be potentially empty ...
        return cells.get(col);
    }

    @Internal
    public CTTable getCTTable(){
        return _table.getXmlObject();
    }

    @Internal
    /* package */ XDDFTable getXDDFTable() {
        return _table;
    }

    @Internal
    /* package */ XDDFTableGrid getTableGrid() {
        return _table.getGrid();
    }

    @Override
    public int getNumberOfColumns() {
        XDDFTableGrid grid = _table.getGrid();
        return grid == null ? 0 : grid.getColumnCount();
    }

    @Override
    public int getNumberOfRows() {
        return _table.getRowCount();
    }

    @Override
    public double getColumnWidth(int idx){
        return Units.toPoints(_table.getGrid().getColumnWidth(idx));
    }

    @Override
    public void setColumnWidth(int idx, double width) {
        _table.getGrid().setColumnWidth(idx, Units.toEMU(width));
    }

    @Override
    public double getRowHeight(int row) {
        return Units.toPoints(_table.getRow(row).getHeight());
    }

    @Override
    public void setRowHeight(int row, double height) {
        _table.getRow(row).setHeight(Units.toEMU(height));
    }

    @Override
    public Iterator<XSLFTableRow> iterator(){
        return _rows.iterator();
    }

    public List<XSLFTableRow> getRows(){
        return Collections.unmodifiableList(_rows);
    }

    public XSLFTableRow addRow(){
        XDDFTableRow tr = _table.addRow();
        XSLFTableRow row = initializeRow(tr);
        _rows.add(row);
        updateRowColIndexes();
        return row;
    }

    private XSLFTableRow initializeRow(XDDFTableRow tr) {
        XSLFTableRow row = new XSLFTableRow(tr, this);
        // default height is 20 points
        row.setHeight(20.0);
        return row;
    }

    /**
     * Insert a new row at the given index.
     * @param rowIdx the row index.
     * @since 5.0.0
     */
    public XSLFTableRow insertRow(int rowIdx) {
        if (getNumberOfRows() < rowIdx) {
            throw new IndexOutOfBoundsException("Cannot insert row at " + rowIdx + "; table has only " + getNumberOfRows() + "rows.");
        }
        XDDFTableRow tr = _table.insertRow(rowIdx);
        XSLFTableRow row = initializeRow(tr);
        for (int i = 0;  i < getNumberOfColumns(); i++) {
            row.addCell();
        }
        _rows.add(rowIdx, row);
        updateRowColIndexes();
        return row;
    }

    /**
     * Remove the row on the given index
     * @param rowIdx the row index
     */
    public void removeRow(int rowIdx) {
        if (getNumberOfRows() < rowIdx) {
            throw new IndexOutOfBoundsException("Cannot remove row at " + rowIdx + "; table has only " + getNumberOfRows() + "rows.");
        }
        _table.removeRow(rowIdx);
        _rows.remove(rowIdx);
        updateRowColIndexes();
    }

    /**
     * Add a new column at the end of the table.
     * @since 4.1.2
     */
    public void addColumn() {
        XDDFTableGrid grid = _table.getGrid();
        long width = grid.getColumnWidth(getNumberOfColumns() - 1);
        grid.addColumn(width);
        for (XSLFTableRow row : _rows) {
            XSLFTableCell cell = row.addCell();
            new XDDFTextBody(cell, cell.getTextBody(true)).initialize();
        }
    }

    /**
     * Insert a new column at the given index.
     * @param colIdx the column index.
     * @since 4.1.2
     */
    public void insertColumn(int colIdx) {
        if (getNumberOfColumns() < colIdx) {
            throw new IndexOutOfBoundsException("Cannot insert column at " + colIdx + "; table has only " + getNumberOfColumns() + "columns.");
        }
        XDDFTableGrid grid = _table.getGrid();
        long width = grid.getColumnWidth(colIdx);
        grid.insertColumn(colIdx, width);
        for (XSLFTableRow row : _rows) {
            XSLFTableCell cell = row.insertCell(colIdx);
            new XDDFTextBody(cell, cell.getTextBody(true)).initialize();
        }
    }

    /**
     * Remove the column at the given index.
     * @param colIdx the column index.
     * @since 4.1.2
     */
    public void removeColumn(int colIdx) {
        if (getNumberOfColumns() < colIdx) {
            throw new IndexOutOfBoundsException("Cannot remove column at " + colIdx + "; table has only " + getNumberOfColumns() + "columns.");
        }
        _table.getGrid().removeColumn(colIdx);
        for (XSLFTableRow row : _rows) {
            row.removeCell(colIdx);
        }
    }

    static CTGraphicalObjectFrame prototype(int shapeId){
        CTGraphicalObjectFrame frame = CTGraphicalObjectFrame.Factory.newInstance();
        CTGraphicalObjectFrameNonVisual nvGr = frame.addNewNvGraphicFramePr();

        var cnv = nvGr.addNewCNvPr();
        cnv.setName("Table " + shapeId);
        cnv.setId(shapeId);
        nvGr.addNewCNvGraphicFramePr().addNewGraphicFrameLocks().setNoGrp(true);
        nvGr.addNewNvPr();

        frame.addNewXfrm();
        XDDFGraphicalObjectData gr = XDDFGraphicalObject.of(frame.addNewGraphic()).getOrCreateGraphicData();
        try (XmlCursor grCur = gr.getXmlObject().newCursor()) {
            grCur.toNextToken();
            grCur.beginElement(new QName(XSLFRelation.NS_DRAWINGML, "tbl"));

            XDDFTable tbl = XDDFTable.newInstance();
            tbl.getOrCreateProperties();
            tbl.getOrCreateGrid();
            try (XmlCursor tblCur = tbl.getXmlObject().newCursor()) {
                tblCur.moveXmlContents(grCur);
            }
        }
        gr.setUri(TABLE_URI);
        return frame;
    }

    /**
     * Merge cells of a table
     */
    @SuppressWarnings("unused")
    public void mergeCells(int firstRow, int lastRow, int firstCol, int lastCol) {

        if(firstRow > lastRow) {
            throw new IllegalArgumentException(
                "Cannot merge, first row > last row : "
                + firstRow + " > " + lastRow
            );
        }

        if(firstCol > lastCol) {
            throw new IllegalArgumentException(
                "Cannot merge, first column > last column : "
                + firstCol + " > " + lastCol
            );
        }

        int rowSpan = (lastRow - firstRow) + 1;
        boolean mergeRowRequired = rowSpan > 1;

        int colSpan = (lastCol - firstCol) + 1;
        boolean mergeColumnRequired = colSpan > 1;

        for(int i = firstRow; i <= lastRow; i++) {

            XSLFTableRow row = _rows.get(i);

            for(int colPos = firstCol; colPos <= lastCol; colPos++) {

                XSLFTableCell cell = row.getCells().get(colPos);

                if(mergeRowRequired) {
                    if(i == firstRow) {
                        cell.setRowSpan(rowSpan);
                    } else {
                        cell.setVMerge();
                    }
                }
                if(mergeColumnRequired) {
                    if(colPos == firstCol) {
                        cell.setGridSpan(colSpan);
                    } else {
                        cell.setHMerge();
                    }
                }
            }
        }
    }

    /**
     * Get assigned TableStyle
     *
     * @return the assigned TableStyle
     *
     * @since 3.15-beta2
     */
    protected XSLFTableStyle getTableStyle() {
        XDDFTableProperties props = _table.getProperties();
        // TODO: support inline table style
        String styleId = props == null ? null : props.getTableStyleId();
        if (styleId == null) {
            return null;
        }

        XSLFTableStyles styles = getSheet().getSlideShow().getTableStyles();
        if (styles == null) {
            return null;
        }
        for (XSLFTableStyle style : styles.getStyles()) {
            if (style.getStyleId().equals(styleId)) {
                return style;
            }
        }
        return null;
    }

    /* package */ void updateRowColIndexes() {
        int rowIdx = 0;
        for (XSLFTableRow xr : this) {
            int colIdx = 0;
            for (XSLFTableCell tc : xr) {
                tc.setRowColIndex(rowIdx, colIdx);
                colIdx++;
            }
            rowIdx++;
        }
    }

    /**
     * Calculates the bounding boxes of all cells and updates the dimension of the table
     */
    public void updateCellAnchor() {
        int rows = getNumberOfRows();
        int cols = getNumberOfColumns();

        double[] colWidths = new double[cols];
        double[] rowHeights = new double[rows];

        for (int row=0; row<rows; row++) {
            rowHeights[row] = getRowHeight(row);
        }
        for (int col=0; col<cols; col++) {
            colWidths[col] = getColumnWidth(col);
        }

        Rectangle2D tblAnc = getAnchor();
        DrawFactory df = DrawFactory.getInstance(null);

        double nextY = tblAnc.getY();
        double nextX = tblAnc.getX();

        // #1 pass - determine row heights, the height values might be too low or 0 ...
        for (int row=0; row<rows; row++) {
            double maxHeight = 0;
            for (int col=0; col<cols; col++) {
                XSLFTableCell tc = getCell(row, col);
                if (tc == null || tc.getGridSpan() != 1 || tc.getRowSpan() != 1) {
                    continue;
                }
                // need to set the anchor before height calculation
                tc.setAnchor(new Rectangle2D.Double(0,0,colWidths[col],0));
                DrawTextShape dts = df.getDrawable(tc);
                maxHeight = Math.max(maxHeight, dts.getTextHeight());
            }
            rowHeights[row] = Math.max(rowHeights[row],maxHeight);
        }

        // #2 pass - init properties
        for (int row=0; row<rows; row++) {
            nextX = tblAnc.getX();
            for (int col=0; col<cols; col++) {
                Rectangle2D bounds = new Rectangle2D.Double(nextX, nextY, colWidths[col], rowHeights[row]);
                XSLFTableCell tc = getCell(row, col);
                if (tc != null) {
                    tc.setAnchor(bounds);
                    nextX += colWidths[col]+DrawTableShape.borderSize;
                }
            }
            nextY += rowHeights[row]+DrawTableShape.borderSize;
        }

        // #3 pass - update merge info
        for (int row=0; row<rows; row++) {
            for (int col=0; col<cols; col++) {
                XSLFTableCell tc = getCell(row, col);
                if (tc == null) {
                    continue;
                }
                Rectangle2D mergedBounds = tc.getAnchor();
                if (col+tc.getGridSpan() > cols || row+tc.getRowSpan() > rows) {
                    LOG.warn("table span past the table end - rendering result is probably wrong");
                }
                for (int col2=col+1; col2<Math.min(col+tc.getGridSpan(), cols); col2++) {
                    XSLFTableCell tc2 = getCell(row, col2);
                    if (tc2 == null) {
                        LOG.warn("unavailable table span - rendering result is probably wrong");
                        continue;
                    }
                    if (tc2.getGridSpan() != 1 || tc2.getRowSpan() != 1) {
                        LOG.warn("invalid table span - rendering result is probably wrong");
                    }
                    mergedBounds.add(tc2.getAnchor());
                }
                for (int row2=row+1; row2<Math.min(row+tc.getRowSpan(), rows); row2++) {
                    XSLFTableCell tc2 = getCell(row2, col);
                    if (tc2 == null) {
                        LOG.warn("unavailable table span - rendering result is probably wrong");
                        continue;
                    }
                    if (tc2.getGridSpan() != 1 || tc2.getRowSpan() != 1) {
                        LOG.warn("invalid table span - rendering result is probably wrong");
                    }
                    mergedBounds.add(tc2.getAnchor());
                }
                tc.setAnchor(mergedBounds);
            }
        }

        setAnchor(new Rectangle2D.Double(tblAnc.getX(),tblAnc.getY(),
                nextX-tblAnc.getX(),
                nextY-tblAnc.getY()));
    }
}
