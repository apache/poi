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

import java.awt.Color;
import java.awt.geom.Rectangle2D;
import java.util.function.BiConsumer;

import org.apache.poi.sl.draw.DrawPaint;
import org.apache.poi.sl.usermodel.ColorStyle;
import org.apache.poi.sl.usermodel.PaintStyle;
import org.apache.poi.sl.usermodel.PaintStyle.SolidPaint;
import org.apache.poi.sl.usermodel.StrokeStyle;
import org.apache.poi.sl.usermodel.StrokeStyle.LineCap;
import org.apache.poi.sl.usermodel.StrokeStyle.LineCompound;
import org.apache.poi.sl.usermodel.StrokeStyle.LineDash;
import org.apache.poi.sl.usermodel.TableCell;
import org.apache.poi.sl.usermodel.VerticalAlignment;
import org.apache.poi.util.Units;
import org.apache.poi.xddf.usermodel.CompoundLine;
import org.apache.poi.xddf.usermodel.LineEndLength;
import org.apache.poi.xddf.usermodel.LineEndType;
import org.apache.poi.xddf.usermodel.LineEndWidth;
import org.apache.poi.xddf.usermodel.OnOffStyleType;
import org.apache.poi.xddf.usermodel.PenAlignment;
import org.apache.poi.xddf.usermodel.PresetLineDash;
import org.apache.poi.xddf.usermodel.XDDFColor;
import org.apache.poi.xddf.usermodel.XDDFColorSchemeBased;
import org.apache.poi.xddf.usermodel.XDDFFillProperties;
import org.apache.poi.xddf.usermodel.XDDFFontReference;
import org.apache.poi.xddf.usermodel.XDDFGradientFillProperties;
import org.apache.poi.xddf.usermodel.XDDFLineProperties;
import org.apache.poi.xddf.usermodel.XDDFNoFillProperties;
import org.apache.poi.xddf.usermodel.XDDFPatternFillProperties;
import org.apache.poi.xddf.usermodel.XDDFPoint2D;
import org.apache.poi.xddf.usermodel.XDDFPositiveSize2D;
import org.apache.poi.xddf.usermodel.XDDFPresetLineDash;
import org.apache.poi.xddf.usermodel.XDDFSolidFillProperties;
import org.apache.poi.xddf.usermodel.XDDFTableCell;
import org.apache.poi.xddf.usermodel.XDDFTableCellProperties;
import org.apache.poi.xddf.usermodel.XDDFTablePartStyle;
import org.apache.poi.xddf.usermodel.XDDFTableProperties;
import org.apache.poi.xddf.usermodel.XDDFTableStyleCellStyle;
import org.apache.poi.xddf.usermodel.XDDFTableStyleTextStyle;
import org.apache.poi.xddf.usermodel.XDDFTransform2D;
import org.apache.poi.xddf.usermodel.text.AnchorType;
import org.apache.poi.xddf.usermodel.text.TextVerticalType;
import org.apache.poi.xddf.usermodel.text.XDDFTextBody;
import org.apache.poi.xslf.usermodel.XSLFPropertiesDelegate.XSLFFillProperties;
import org.apache.poi.xslf.usermodel.XSLFTableStyle.TablePartStyle;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.drawingml.x2006.main.CTLineEndProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTLineProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTRegularTextRun;
import org.openxmlformats.schemas.drawingml.x2006.main.CTSchemeColor;
import org.openxmlformats.schemas.drawingml.x2006.main.CTSolidColorFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableCellProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextBody;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextCharacterProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextField;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextLineBreak;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraph;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTransform2D;

/**
 * Represents a cell of a table in a .pptx presentation
 * <p>
 * PowerPoint draws an edge shared by two cells from the bottom or right border of the upper or left cell,
 * even if that border is unset or has no fill, and it ignores the borders of merged-away cells.
 * So setting or removing a border also updates the other cell sharing that edge. For a merged-away cell,
 * it also updates the first cell of the merged range and all the neighbours along the merged range.
 * If two cells set the same shared edge, the last call wins.
 * Merging cells does not update existing borders, so merge the cells before setting their borders.
 */
public class XSLFTableCell extends XSLFTextShape implements TableCell<XSLFShape, XSLFTextParagraph> {
    private final XDDFTableCell cell;
    private XDDFTableCellProperties _tcPr;
    private final XSLFTable table;
    private int row, col;

    /**
     * Volatile/temporary anchor - e.g. for rendering
     */
    private Rectangle2D anchor;

    /* package */ XSLFTableCell(XDDFTableCell cell, XSLFTable table) {
        super(cell.getXmlObject(), table.getSheet());
        this.cell = cell;
        this.table = table;
    }

    @Override
    protected CTTextBody getTextBody(boolean create) {
        XDDFTableCell cell = getCell();
        CTTextBody txBody = cell.getTextBody();
        if (txBody == null && create) {
            XDDFTextBody body = new XDDFTextBody(this);
            cell.setTextBody(body.getXmlObject());
            txBody = cell.getTextBody();
        }
        return txBody;
    }

    static XDDFTableCell prototype() {
        XDDFTableCell cell = XDDFTableCell.newInstance();
        XDDFTableCellProperties pr = cell.getOrCreateProperties();
        pr.getOrCreateLeftLineProperties().setFillProperties(new XDDFNoFillProperties());
        pr.getOrCreateRightLineProperties().setFillProperties(new XDDFNoFillProperties());
        pr.getOrCreateTopLineProperties().setFillProperties(new XDDFNoFillProperties());
        pr.getOrCreateBottomLineProperties().setFillProperties(new XDDFNoFillProperties());
        return cell;
    }

    @SuppressWarnings("WeakerAccess")
    protected CTTableCellProperties getCellProperties(boolean create) {
        XDDFTableCellProperties props = getDrawingCellProperties(create);
        return props == null ? null : props.getXmlObject();
    }

    /**
     * @since 6.1.0
     */
    @SuppressWarnings("WeakerAccess")
    protected XDDFTableCellProperties getDrawingCellProperties(boolean create) {
        if (_tcPr == null) {
            XDDFTableCell cell = getCell();
            _tcPr = cell.getProperties();
            if (_tcPr == null && create) {
                _tcPr = cell.getOrCreateProperties();
            }
        }
        return _tcPr;
    }

    @Override
    public void setLeftInset(double margin) {
        getDrawingCellProperties(true).setLeftMargin(Units.toEMU(margin));
    }

    @Override
    public void setRightInset(double margin) {
        getDrawingCellProperties(true).setRightMargin(Units.toEMU(margin));
    }

    @Override
    public void setTopInset(double margin) {
        getDrawingCellProperties(true).setTopMargin(Units.toEMU(margin));
    }

    @Override
    public void setBottomInset(double margin) {
        getDrawingCellProperties(true).setBottomMargin(Units.toEMU(margin));
    }

    private CTLineProperties getCTLine(BorderEdge edge, boolean create) {
        if (edge == null) {
            throw new IllegalArgumentException("BorderEdge needs to be specified.");
        }

        CTTableCellProperties pr = getCellProperties(create);
        if (pr == null) {
            return null;
        }

        return switch (edge) {
            case bottom -> (pr.isSetLnB()) ? pr.getLnB() : (create ? pr.addNewLnB() : null);
            case left -> (pr.isSetLnL()) ? pr.getLnL() : (create ? pr.addNewLnL() : null);
            case top -> (pr.isSetLnT()) ? pr.getLnT() : (create ? pr.addNewLnT() : null);
            case right -> (pr.isSetLnR()) ? pr.getLnR() : (create ? pr.addNewLnR() : null);
            default -> null;
        };
    }

    public XDDFLineProperties getBorderProperties(BorderEdge edge) {
        CTLineProperties props = getCTLine(edge, false);
        return (props == null) ? null : new XDDFLineProperties(props);
    }

    public void setBorderProperties(BorderEdge edge, XDDFLineProperties properties) {
        CTLineProperties props = getCTLine(edge, true);
        if (props != null) {
            props.set(properties.getXmlObject().copy());
            syncBorder(edge);
        }
    }

    /**
     * Copies a border to the cells which share its edge
     */
    private void syncBorder(BorderEdge edge) {
        final CTLineProperties ln = getCTLine(edge, false);
        forEachSharedEdge(edge, (cell, sharedEdge) -> cell.getCTLine(sharedEdge, true).set(ln));
    }

    private void forEachSharedEdge(BorderEdge edge, BiConsumer<XSLFTableCell, BorderEdge> action) {
        final XSLFTableCell first = getFirstMergedCell();
        final int firstRow = first.row;
        final int firstCol = first.col;
        final int lastRow = Math.min(firstRow + first.getRowSpan(), table.getNumberOfRows()) - 1;
        final int lastCol = Math.min(firstCol + first.getGridSpan(), table.getNumberOfColumns()) - 1;

        // the borders of the first cell apply to the whole merged range
        final boolean outerEdge = first == this || switch (edge) {
            case top -> row == firstRow;
            case bottom -> row == lastRow;
            case left -> col == firstCol;
            case right -> col == lastCol;
        };
        // the edges inside a merged range aren't visible
        if (!outerEdge) {
            return;
        }

        if (first != this) {
            action.accept(first, edge);
        }

        switch (edge) {
            case top -> applyToRow(firstRow - 1, firstCol, lastCol, BorderEdge.bottom, action);
            case bottom -> applyToRow(lastRow + 1, firstCol, lastCol, BorderEdge.top, action);
            case left -> applyToColumn(firstCol - 1, firstRow, lastRow, BorderEdge.right, action);
            case right -> applyToColumn(lastCol + 1, firstRow, lastRow, BorderEdge.left, action);
        }
    }

    private void applyToRow(int rowIdx, int firstCol, int lastCol, BorderEdge edge,
            BiConsumer<XSLFTableCell, BorderEdge> action) {
        for (int colIdx = firstCol; colIdx <= lastCol; colIdx++) {
            XSLFTableCell cell = table.getCell(rowIdx, colIdx);
            if (cell != null) {
                action.accept(cell, edge);
            }
        }
    }

    private void applyToColumn(int colIdx, int firstRow, int lastRow, BorderEdge edge,
            BiConsumer<XSLFTableCell, BorderEdge> action) {
        for (int rowIdx = firstRow; rowIdx <= lastRow; rowIdx++) {
            XSLFTableCell cell = table.getCell(rowIdx, colIdx);
            if (cell != null) {
                action.accept(cell, edge);
            }
        }
    }

    /**
     * @return the first cell of the merged range containing this cell, or this cell if it isn't merged
     */
    private XSLFTableCell getFirstMergedCell() {
        XSLFTableCell first = this;
        while (first.isHMerged() && first.col > 0) {
            XSLFTableCell previous = table.getCell(first.row, first.col - 1);
            if (previous == null) {
                break;
            }
            first = previous;
        }
        while (first.isVMerged() && first.row > 0) {
            XSLFTableCell previous = table.getCell(first.row - 1, first.col);
            if (previous == null) {
                break;
            }
            first = previous;
        }
        return first;
    }

    private boolean isHMerged() {
        return getCell().isHMerge();
    }

    private boolean isVMerged() {
        return getCell().isVMerge();
    }

    @Override
    public void removeBorder(BorderEdge edge) {
        removeOwnBorder(edge);
        forEachSharedEdge(edge, XSLFTableCell::removeOwnBorder);
    }

    private void removeOwnBorder(BorderEdge edge) {
        CTTableCellProperties pr = getCellProperties(false);
        if (pr == null) {
            return;
        }
        switch (edge) {
        case bottom:
            if (pr.isSetLnB()) {
                pr.unsetLnB();
            }
            break;
        case left:
            if (pr.isSetLnL()) {
                pr.unsetLnL();
            }
            break;
        case top:
            if (pr.isSetLnT()) {
                pr.unsetLnT();
            }
            break;
        case right:
            if (pr.isSetLnR()) {
                pr.unsetLnR();
            }
            break;
        default:
            throw new IllegalArgumentException();
        }
    }

    @Override
    public StrokeStyle getBorderStyle(final BorderEdge edge) {
        final Double width = getBorderWidth(edge);
        return (width == null) ? null : new StrokeStyle() {
            @Override
            public PaintStyle getPaint() {
                return DrawPaint.createSolidPaint(getBorderColor(edge));
            }

            @Override
            public LineCap getLineCap() {
                return getBorderCap(edge);
            }

            @Override
            public LineDash getLineDash() {
                return getBorderDash(edge);
            }

            @Override
            public LineCompound getLineCompound() {
                return getBorderCompound(edge);
            }

            @Override
            public double getLineWidth() {
                return width;
            }
        };
    }

    @Override
    public void setBorderStyle(BorderEdge edge, StrokeStyle style) {
        if (style == null) {
            throw new IllegalArgumentException("StrokeStyle needs to be specified.");
        }

        LineCap cap = style.getLineCap();
        if (cap != null) {
            setBorderCap(edge, cap);
        }

        LineCompound compound = style.getLineCompound();
        if (compound != null) {
            setBorderCompound(edge, compound);
        }

        LineDash dash = style.getLineDash();
        if (dash != null) {
            setBorderDash(edge, dash);
        }

        double width = style.getLineWidth();
        setBorderWidth(edge, width);
    }

    @SuppressWarnings("WeakerAccess")
    public Double getBorderWidth(BorderEdge edge) {
        CTLineProperties ln = getCTLine(edge, false);
        return (ln == null || !ln.isSetW()) ? null : Units.toPoints(ln.getW());
    }

    @Override
    public void setBorderWidth(BorderEdge edge, double width) {
        final CTLineProperties ln = getCTLine(edge, true);
        if (ln == null) {
            return;
        }
        ln.setW(Units.toEMU(width));
        syncBorder(edge);
    }

    private CTLineProperties setBorderDefaults(BorderEdge edge) {
        final CTLineProperties ln = getCTLine(edge, true);
        if (ln == null) {
            throw new IllegalStateException("CTLineProperties couldn't be initialized");
        }

        if (ln.isSetNoFill()) {
            ln.unsetNoFill();
        }

        XDDFLineProperties xln = new XDDFLineProperties(ln);
        if (!ln.isSetPrstDash()) {
            xln.setPresetDash(new XDDFPresetLineDash(PresetLineDash.SOLID));
        }
        if (!ln.isSetCmpd()) {
            xln.setCompoundLine(CompoundLine.SINGLE);
        }
        if (!ln.isSetAlgn()) {
            xln.setPenAlignment(PenAlignment.CENTER);
        }
        if (!ln.isSetCap()) {
            xln.setLineCap(org.apache.poi.xddf.usermodel.LineCap.FLAT);
        }
        if (!ln.isSetRound()) {
            ln.addNewRound();
        }

        if (!ln.isSetHeadEnd()) {
            CTLineEndProperties hd = ln.addNewHeadEnd();
            hd.setType(LineEndType.NONE.toOoxml());
            hd.setW(LineEndWidth.MEDIUM.toOoxml());
            hd.setLen(LineEndLength.MEDIUM.toOoxml());
        }

        if (!ln.isSetTailEnd()) {
            CTLineEndProperties tl = ln.addNewTailEnd();
            tl.setType(LineEndType.NONE.toOoxml());
            tl.setW(LineEndWidth.MEDIUM.toOoxml());
            tl.setLen(LineEndLength.MEDIUM.toOoxml());
        }

        return ln;
    }

    @Override
    public void setBorderColor(BorderEdge edge, Color color) {
        if (color == null) {
            throw new IllegalArgumentException("Colors need to be specified.");
        }

        final CTLineProperties ln = setBorderDefaults(edge);
        if (ln.isSetSolidFill()) {
            ln.unsetSolidFill();
        }
        CTSolidColorFillProperties fill = ln.addNewSolidFill();
        XSLFColor c = new XSLFColor(fill, getSheet().getTheme(), fill.getSchemeClr(), getSheet());
        c.setColor(color);
        syncBorder(edge);
    }

    @SuppressWarnings("WeakerAccess")
    public Color getBorderColor(BorderEdge edge) {
        CTLineProperties ln = getCTLine(edge, false);
        if (ln == null || ln.isSetNoFill() || !ln.isSetSolidFill()) {
            return null;
        }

        CTSolidColorFillProperties fill = ln.getSolidFill();
        XSLFColor c = new XSLFColor(fill, getSheet().getTheme(), fill.getSchemeClr(), getSheet());
        return c.getColor();
    }

    @SuppressWarnings("WeakerAccess")
    public LineCompound getBorderCompound(BorderEdge edge) {
        CTLineProperties ln = getCTLine(edge, false);
        if (ln == null || ln.isSetNoFill() || !ln.isSetSolidFill() || !ln.isSetCmpd()) {
            return null;
        }

        return LineCompound.fromOoxmlId(ln.getCmpd().intValue());
    }

    @Override
    public void setBorderCompound(BorderEdge edge, LineCompound compound) {
        if (compound == null) {
            throw new IllegalArgumentException("LineCompound need to be specified.");
        }

        CTLineProperties ln = setBorderDefaults(edge);
        new XDDFLineProperties(ln).setCompoundLine(CompoundLine.valueOf(compound.name()));
        syncBorder(edge);
    }

    @SuppressWarnings("WeakerAccess")
    public LineDash getBorderDash(BorderEdge edge) {
        CTLineProperties ln = getCTLine(edge, false);
        if (ln == null || ln.isSetNoFill() || !ln.isSetSolidFill() || !ln.isSetPrstDash()) {
            return null;
        }

        return LineDash.fromOoxmlId(ln.getPrstDash().getVal().intValue());
    }

    @Override
    public void setBorderDash(BorderEdge edge, LineDash dash) {
        if (dash == null) {
            throw new IllegalArgumentException("LineDash need to be specified.");
        }

        CTLineProperties ln = setBorderDefaults(edge);
        new XDDFLineProperties(ln).setPresetDash(new XDDFPresetLineDash(PresetLineDash.fromOoxmlId(dash.ooxmlId)));
        syncBorder(edge);
    }

    @SuppressWarnings("WeakerAccess")
    public LineCap getBorderCap(BorderEdge edge) {
        CTLineProperties ln = getCTLine(edge, false);
        if (ln == null || ln.isSetNoFill() || !ln.isSetSolidFill() || !ln.isSetCap()) {
            return null;
        }

        return LineCap.fromOoxmlId(ln.getCap().intValue());
    }

    @SuppressWarnings("WeakerAccess")
    public void setBorderCap(BorderEdge edge, LineCap cap) {
        if (cap == null) {
            throw new IllegalArgumentException("LineCap need to be specified.");
        }

        CTLineProperties ln = setBorderDefaults(edge);
        new XDDFLineProperties(ln).setLineCap(org.apache.poi.xddf.usermodel.LineCap.valueOf(cap.name()));
        syncBorder(edge);
    }

    /**
     * Specifies a solid color fill. The shape is filled entirely with the
     * specified color.
     *
     * @param color
     *            the solid color fill. The value of <code>null</code> unsets
     *            the solidFIll attribute from the underlying xml
     */
    @Override
    public void setFillColor(Color color) {
        XDDFTableCellProperties spPr = getDrawingCellProperties(true);
        if (color == null) {
            if (spPr.getFillProperties() instanceof XDDFSolidFillProperties) {
                spPr.setFillProperties(null);
            }
            return;
        }

        XDDFSolidFillProperties fill;
        if (spPr.getFillProperties() instanceof XDDFSolidFillProperties solid) {
            fill = solid;
        } else {
            spPr.setFillProperties(new XDDFSolidFillProperties());
            // XmlBeans copies the fill into the document, so operate on the attached
            // copy instead of the detached original
            fill = (XDDFSolidFillProperties) spPr.getFillProperties();
        }
        XDDFColor fillColor = fill.getColor();
        CTSchemeColor phClr = fillColor instanceof XDDFColorSchemeBased scheme ? scheme.getSchemeColor() : null;
        XSLFColor c = new XSLFColor(fill.getXmlObject(), getSheet().getTheme(), phClr, getSheet());
        c.setColor(color);
    }

    /**
     *
     * @return solid fill color of null if not set
     */
    @Override
    public Color getFillColor() {
        PaintStyle ps = getFillPaint();
        if (ps instanceof SolidPaint) {
            ColorStyle cs = ((SolidPaint) ps).getSolidColor();
            return DrawPaint.applyColorTransform(cs);
        }

        return null;
    }

    @SuppressWarnings("resource")
    @Override
    public PaintStyle getFillPaint() {
        XSLFSheet sheet = getSheet();
        XSLFTheme theme = sheet.getTheme();
        final boolean hasPlaceholder = getPlaceholder() != null;
        XmlObject props = getCellProperties(false);
        XSLFFillProperties fp = XSLFPropertiesDelegate.getFillDelegate(props);
        if (fp != null) {
            PaintStyle paint = selectPaint(fp, null, sheet.getPackagePart(), theme, hasPlaceholder);
            if (paint != null) {
                return paint;
            }
        }

        XDDFTablePartStyle tps = getTablePartStyle(null);
        XDDFTableStyleCellStyle tcStyle = tps == null ? null : tps.getCellStyle();
        if (tcStyle == null || (!tcStyle.isSetFill() && !tcStyle.isSetFillReference())) {
            tps = getTablePartStyle(TablePartStyle.wholeTbl);
            tcStyle = tps == null ? null : tps.getCellStyle();
            if (tcStyle == null) {
                return null;
            }
        }

        XMLSlideShow slideShow = sheet.getSlideShow();
        // the properties delegate works on raw xml beans, so unwrap at this boundary
        if (tcStyle.isSetFill()) {
            props = tcStyle.getXmlObject().getFill();
        } else if (tcStyle.isSetFillReference()) {
            props = tcStyle.getXmlObject().getFillRef();
        } else {
            return null;
        }

        fp = XSLFPropertiesDelegate.getFillDelegate(props);
        if (fp != null) {
            PaintStyle paint = selectPaint(fp, null, slideShow.getPackagePart(), theme, hasPlaceholder);
            if (paint != null) {
                return paint;
            }
        }

        return null;
    }

    /**
     * Retrieves the part style depending on the location of this cell
     *
     * @param tablePartStyle
     *            the part to be returned, usually this is null and only set
     *            when used as a helper method
     * @return the table part style
     */
    private XDDFTablePartStyle getTablePartStyle(TablePartStyle tablePartStyle) {
        XDDFTableProperties pr = table.getDrawingTable().getProperties();
        if (pr == null) {
            return null;
        }

        boolean bandRow = Boolean.TRUE.equals(pr.getBandRow());
        boolean firstRow = Boolean.TRUE.equals(pr.getFirstRow());
        boolean lastRow = Boolean.TRUE.equals(pr.getLastRow());
        boolean bandCol = Boolean.TRUE.equals(pr.getBandCol());
        boolean firstCol = Boolean.TRUE.equals(pr.getFirstCol());
        boolean lastCol = Boolean.TRUE.equals(pr.getLastCol());

        TablePartStyle tps;
        if (tablePartStyle != null) {
            tps = tablePartStyle;
        } else if (row == 0 && firstRow) {
            tps = TablePartStyle.firstRow;
        } else if (row == table.getNumberOfRows() - 1 && lastRow) {
            tps = TablePartStyle.lastRow;
        } else if (col == 0 && firstCol) {
            tps = TablePartStyle.firstCol;
        } else if (col == table.getNumberOfColumns() - 1 && lastCol) {
            tps = TablePartStyle.lastCol;
        } else {
            tps = TablePartStyle.wholeTbl;

            int br = row + (firstRow ? 1 : 0);
            int bc = col + (firstCol ? 1 : 0);
            if (bandRow) {
                if ((br & 1) == 0) {
                    tps = TablePartStyle.band1H;
                } else {
                    tps = TablePartStyle.band2H;
                }
            } else if (bandCol) {
                if ((bc & 1) == 0) {
                    tps = TablePartStyle.band1V;
                } else {
                    tps = TablePartStyle.band2V;
                }
            }
        }

        XSLFTableStyle tabStyle = table.getTableStyle();
        if (tabStyle == null) {
            return null;
        }

        XDDFTablePartStyle part = tabStyle.getDrawingTablePartStyle(tps);
        return (part == null) ? tabStyle.getDrawingTablePartStyle(TablePartStyle.wholeTbl) : part;
    }

    void setGridSpan(int gridSpan_) {
        getCell().setGridSpan(gridSpan_);
    }

    @Override
    public int getGridSpan() {
        return getCell().getGridSpan();
    }

    void setRowSpan(int rowSpan_) {
        getCell().setRowSpan(rowSpan_);
    }

    @Override
    public int getRowSpan() {
        return getCell().getRowSpan();
    }

    void setHMerge() {
        getCell().setHMerge(true);
    }

    void setVMerge() {
        getCell().setVMerge(true);
    }

    @Override
    public void setVerticalAlignment(VerticalAlignment anchor) {
        XDDFTableCellProperties cellProps = getDrawingCellProperties(true);
        if (anchor == null) {
            cellProps.setAnchor(null);
        } else {
            cellProps.setAnchor(switch (anchor) {
                case TOP -> AnchorType.TOP;
                case MIDDLE -> AnchorType.CENTER;
                case BOTTOM -> AnchorType.BOTTOM;
                case JUSTIFIED -> AnchorType.JUSTIFIED;
                case DISTRIBUTED -> AnchorType.DISTRIBUTED;
            });
        }
    }

    @Override
    public VerticalAlignment getVerticalAlignment() {
        XDDFTableCellProperties cellProps = getDrawingCellProperties(false);

        VerticalAlignment align = VerticalAlignment.TOP;
        if (cellProps != null && cellProps.getAnchor() != null) {
            align = switch (cellProps.getAnchor()) {
                case TOP -> VerticalAlignment.TOP;
                case CENTER -> VerticalAlignment.MIDDLE;
                case BOTTOM -> VerticalAlignment.BOTTOM;
                case JUSTIFIED -> VerticalAlignment.JUSTIFIED;
                case DISTRIBUTED -> VerticalAlignment.DISTRIBUTED;
            };
        }
        return align;
    }

    /**
     * @since 3.15-beta2
     */
    @Override
    public void setTextDirection(TextDirection orientation) {
        XDDFTableCellProperties cellProps = getDrawingCellProperties(true);
        if (orientation == null) {
            cellProps.setTextDirection(null);
        } else {
            cellProps.setTextDirection(switch (orientation) {
                case VERTICAL -> TextVerticalType.VERTICAL;
                case VERTICAL_270 -> TextVerticalType.VERTICAL_270;
                case STACKED -> TextVerticalType.WORD_ART_VERTICAL;
                default -> TextVerticalType.HORIZONTAL;
            });
        }
    }

    /**
     * @since 3.15-beta2
     */
    @Override
    public TextDirection getTextDirection() {
        XDDFTableCellProperties cellProps = getDrawingCellProperties(false);

        TextVerticalType orientation;
        if (cellProps != null && cellProps.getTextDirection() != null) {
            orientation = cellProps.getTextDirection();
        } else {
            orientation = TextVerticalType.HORIZONTAL;
        }

        return switch (orientation) {
            case VERTICAL, EAST_ASIAN_VERTICAL, MONGOLIAN_VERTICAL ->
                    TextDirection.VERTICAL;
            case VERTICAL_270 -> TextDirection.VERTICAL_270;
            case WORD_ART_VERTICAL, WORD_ART_VERTICAL_RTL ->
                    TextDirection.STACKED;
            default -> TextDirection.HORIZONTAL;
        };
    }

    private XDDFTableCell getCell() {
        return cell != null ? cell : XDDFTableCell.of(getXmlObject());
    }

    /* package */ void setRowColIndex(int row, int col) {
        this.row = row;
        this.col = col;
    }

    /**
     * Return a fake-xfrm which is used for calculating the text height
     */
    protected CTTransform2D getXfrm() {
        Rectangle2D anc = getAnchor();
        CTTransform2D xfrm = CTTransform2D.Factory.newInstance();
        XDDFTransform2D xfrm2d = XDDFTransform2D.of(xfrm);
        xfrm2d.setOffset(new XDDFPoint2D(Units.toEMU(anc.getX()), Units.toEMU(anc.getY())));
        xfrm2d.setExtension(new XDDFPositiveSize2D(Units.toEMU(anc.getWidth()), Units.toEMU(anc.getHeight())));
        return xfrm;
    }

    /**
     * There's no real anchor for table cells - this method is used to
     * temporarily store the location of the cell for a later retrieval, e.g.
     * for rendering
     *
     * @since 3.15-beta2
     */
    @Override
    public void setAnchor(Rectangle2D anchor) {
        if (this.anchor == null) {
            this.anchor = (Rectangle2D) anchor.clone();
        } else {
            this.anchor.setRect(anchor);
        }
    }

    /**
     * @since 3.15-beta2
     */
    @Override
    public Rectangle2D getAnchor() {
        if (anchor == null) {
            table.updateCellAnchor();
        }
        // anchor should be set, after updateCellAnchor is through
        assert (anchor != null);
        return anchor;
    }

    /**
     * @since 3.15-beta2
     */
    @Override
    public boolean isMerged() {
        return isHMerged() || isVMerged();
    }

    /**
     * @since 3.15-beta2
     */
    @Override
    protected XSLFCellTextParagraph newTextParagraph(CTTextParagraph p) {
        return new XSLFCellTextParagraph(p, this);
    }

    @Override
    protected XmlObject getShapeProperties() {
        return getCellProperties(false);
    }

    /**
     * @since 3.15-beta2
     */
    private final class XSLFCellTextParagraph extends XSLFTextParagraph {
        private XSLFCellTextParagraph(CTTextParagraph p, XSLFTextShape shape) {
            super(p, shape);
        }

        @Override
        protected XSLFCellTextRun newTextRun(CTRegularTextRun r) {
            return new XSLFCellTextRun(r, this);
        }
        
        @Override
        protected XSLFCellTextRun newTextRun(CTTextField r) {
            return new XSLFCellTextRun(r, this);
        }
        
        @Override
        protected XSLFCellTextRun newTextRun(CTTextLineBreak r) {
            return new XSLFCellTextRun(r, this);
        }
    }

    /**
     * @since 3.15-beta2
     */
    private final class XSLFCellTextRun extends XSLFTextRun {
        private XSLFCellTextRun(CTRegularTextRun r, XSLFTextParagraph p) {
            super(r, p);
        }
        
        private XSLFCellTextRun(CTTextField r, XSLFTextParagraph p) {
            super(r, p);
        }
        
        private XSLFCellTextRun(CTTextLineBreak r, XSLFTextParagraph p) {
            super(r, p);
        }

        @Override
        public PaintStyle getFontColor() {
            XDDFTableStyleTextStyle txStyle = getTextStyle();
            if (txStyle == null || txStyle.getColor() == null) {
                txStyle = getFallbackTextStyle();
            }
            if (txStyle == null) {
                // No table styling, so just use the text run output
                return super.getFontColor();
            } else {
                final CTTextCharacterProperties props = this.getRPr(false);
                final XSLFFillProperties fp = XSLFPropertiesDelegate.getFillDelegate(props);
                final XDDFFillProperties fill = fp == null ? null : fp.getFill();
                if (fill instanceof XDDFSolidFillProperties
                        || fill instanceof XDDFGradientFillProperties
                        || fill instanceof XDDFPatternFillProperties) {
                    // If this run has style set locally, then it overrides table cell style.
                    return super.getFontColor();
                } else {
                    // Otherwise just use the properties from the table cell style.
                    CTSchemeColor phClr = null;
                    XDDFFontReference fontRef = txStyle.getFontReference();
                    if (fontRef != null) {
                        XDDFColor fontColor = fontRef.getColor();
                        if (fontColor instanceof XDDFColorSchemeBased scheme) {
                            phClr = scheme.getSchemeColor();
                        }
                    }

                    XSLFTheme theme = getSheet().getTheme();
                    try {
                        final XSLFColor c = new XSLFColor(txStyle.getXmlObject(), theme, phClr, getSheet());
                        return DrawPaint.createSolidPaint(c.getColorStyle());
                    } catch (IllegalArgumentException e) {
                        return super.getFontColor();
                    }
                }
            }
        }

        @Override
        public boolean isBold() {
            XDDFTableStyleTextStyle txStyle = getTextStyle();
            if (txStyle == null) {
                // No table styling, so just use the text run output
                return super.isBold();
            } else {
                final CTTextCharacterProperties rPr = super.getRPr(false);
                if (rPr != null && rPr.isSetB()) {
                    // If this run has bold set locally, then it overrides table cell style.
                    return rPr.getB();
                } else {
                    // Otherwise just use the properties from the table cell style.
                    return txStyle.getBold() == OnOffStyleType.ON;
                }
            }
        }

        @Override
        public boolean isItalic() {
            XDDFTableStyleTextStyle txStyle = getTextStyle();
            if (txStyle == null) {
                // No table styling, so just use the text run output
                return super.isItalic();
            } else {
                final CTTextCharacterProperties rPr = super.getRPr(false);
                if (rPr != null && rPr.isSetI()) {
                    // If this run has italic set locally, then it overrides table cell style.
                    return rPr.getI();
                } else {
                    // Otherwise just use the properties from the table cell style.
                    return txStyle.getItalic() == OnOffStyleType.ON;
                }
            }
        }

        private XDDFTableStyleTextStyle getTextStyle() {
            XDDFTablePartStyle tps = getTablePartStyle(null);
            if (tps == null || tps.getTextStyle() == null) {
                return getFallbackTextStyle();
            }
            return tps.getTextStyle();
        }

        private XDDFTableStyleTextStyle getFallbackTextStyle() {
            XDDFTablePartStyle tps = getTablePartStyle(TablePartStyle.wholeTbl);
            return (tps == null) ? null : tps.getTextStyle();
        }
    }
}
