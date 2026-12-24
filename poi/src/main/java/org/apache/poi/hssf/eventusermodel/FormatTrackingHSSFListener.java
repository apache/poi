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
package org.apache.poi.hssf.eventusermodel;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.hssf.record.CellValueRecordInterface;
import org.apache.poi.hssf.record.DateWindow1904Record;
import org.apache.poi.hssf.record.ExtendedFormatRecord;
import org.apache.poi.hssf.record.FormatRecord;
import org.apache.poi.hssf.record.FormulaRecord;
import org.apache.poi.hssf.record.NumberRecord;
import org.apache.poi.hssf.record.Record;
import org.apache.poi.hssf.usermodel.HSSFDataFormat;
import org.apache.poi.hssf.usermodel.HSSFDataFormatter;
import org.apache.poi.util.LocaleUtil;

import static org.apache.logging.log4j.util.Unbox.box;

/**
 * A proxy HSSFListener that keeps track of the document formatting records, and
 * provides an easy way to look up the format strings used by cells from their
 * ids.
 */
public class FormatTrackingHSSFListener implements HSSFListener {
    private static final Logger LOG = PoiLogManager.getLogger(FormatTrackingHSSFListener.class);
    private final HSSFListener _childListener;
    private final HSSFDataFormatter _formatter;
    private final NumberFormat _defaultFormat;
    private final Map<Integer, FormatRecord> _customFormatRecords = new HashMap<>();
    private final List<ExtendedFormatRecord> _xfRecords = new ArrayList<>();
    private boolean _useFileFormatsForBuiltinIndexes;
    private boolean _date1904;

    /**
     * Creates a format tracking wrapper around the given listener, using
     * the {@link Locale#getDefault() default locale} for the formats.
     *
     * @param childListener the listener to be wrapped
     */
    public FormatTrackingHSSFListener(HSSFListener childListener) {
        this(childListener, LocaleUtil.getUserLocale());
    }

    /**
     * Creates a format tracking wrapper around the given listener, using
     * the given locale for the formats.
     *
     * @param childListener the listener to be wrapped
     * @param locale the locale for the formats
     */
    public FormatTrackingHSSFListener(
            HSSFListener childListener, Locale locale) {
        _childListener = childListener;
        _formatter = new HSSFDataFormatter(locale);
        _defaultFormat = NumberFormat.getInstance(locale);
    }

    /**
     * Whether format strings for built-in format indexes are taken from the
     * FORMAT records in the file, where the file defines them.
     *
     * @return {@code true} if the file's FORMAT records take precedence over
     * the built-in format strings
     * @see #setUseFileFormatsForBuiltinIndexes(boolean)
     * @since 6.0.0
     */
    public boolean isUseFileFormatsForBuiltinIndexes() {
        return _useFileFormatsForBuiltinIndexes;
    }

    /**
     * Sets whether format strings for built-in format indexes are taken from
     * the FORMAT records in the file, where the file defines them.
     * <p>
     * Excel writes FORMAT records for some built-in indexes, and their content
     * depends on the locale that Excel ran in (e.g. the currency formats 5-8,
     * 42 and 44 use that locale's currency symbol). With this enabled,
     * {@link #getFormatString(int)} returns the file's format string for such
     * indexes, as {@link HSSFDataFormat#getFormat(short)} does. It falls back
     * to {@link HSSFDataFormat#getBuiltinFormat(short)} when the file defines
     * nothing for the index.
     * <p>
     * Defaults to {@code false}, which always returns the built-in format
     * string for built-in indexes.
     *
     * @param useFileFormatsForBuiltinIndexes {@code true} to prefer the file's
     * FORMAT records for built-in indexes
     * @since 6.0.0
     */
    public void setUseFileFormatsForBuiltinIndexes(boolean useFileFormatsForBuiltinIndexes) {
        _useFileFormatsForBuiltinIndexes = useFileFormatsForBuiltinIndexes;
    }

    protected int getNumberOfCustomFormats() {
        return _customFormatRecords.size();
    }

    protected int getNumberOfExtendedFormats() {
        return _xfRecords.size();
    }

    /**
     * Process this record ourselves, and then pass it on to our child listener
     */
    @Override
    public void processRecord(Record record) {
        // Handle it ourselves
        processRecordInternally(record);

        // Now pass on to our child
        _childListener.processRecord(record);
    }

    /**
     * Process the record ourselves, but do not pass it on to the child
     * Listener.
     *
     * @param record the record to be processed
     */
    public void processRecordInternally(Record record) {
        if (record instanceof FormatRecord fr) {
            _customFormatRecords.put(Integer.valueOf(fr.getIndexCode()), fr);
        }
        if (record instanceof ExtendedFormatRecord xr) {
            _xfRecords.add(xr);
        }
        if (record instanceof DateWindow1904Record dr) {
            _date1904 = dr.getWindowing() == 1;
        }
    }

    /**
     * Whether the workbook uses the 1904 date system, as its {@link DateWindow1904Record}
     * says. The record comes before the cells of the workbook, and
     * {@link #formatNumberDateCell(CellValueRecordInterface)} formats dates accordingly.
     *
     * @return {@code true} if a record for the 1904 date system has been processed
     * @since 6.1.0
     */
    public boolean isDate1904() {
        return _date1904;
    }

    /**
     * Formats the given numeric of date cells contents as a String, in as
     * close as we can to the way that Excel would do so. Uses the various
     * format records to manage this.
     *
     * TODO - move this to a central class in such a way that hssf.usermodel can
     * make use of it too
     *
     * @param cell the cell
     *
     * @return the given numeric of date cells contents as a String
     */
    public String formatNumberDateCell(CellValueRecordInterface cell) {
        double value;
        if (cell instanceof NumberRecord nr) {
            value = nr.getValue();
        } else if (cell instanceof FormulaRecord fr) {
            value = fr.getValue();
        } else {
            throw new IllegalArgumentException("Unsupported CellValue Record passed in " + cell);
        }

        // Get the built in format, if there is one
        int formatIndex = getFormatIndex(cell);
        String formatString = getFormatString(cell);

        if (formatString == null) {
            return _defaultFormat.format(value);
        }
        // Format, using the nice new
        // HSSFDataFormatter to do the work for us
        return _formatter.formatRawCellContents(value, formatIndex, formatString, _date1904);
    }

    /**
     * Returns the format string, eg $##.##, for the given number format index.
     * <p>
     * For built-in indexes, see {@link #setUseFileFormatsForBuiltinIndexes(boolean)}.
     *
     * @param formatIndex the format index
     *
     * @return the format string
     */
    public String getFormatString(int formatIndex) {
        String format = null;
        if (formatIndex >= HSSFDataFormat.getNumberOfBuiltinBuiltinFormats()) {
            FormatRecord tfr = _customFormatRecords.get(Integer.valueOf(formatIndex));
            if (tfr == null) {
                LOG.atError().log("Requested format at index {}, but it wasn't found", box(formatIndex));
            } else {
                format = tfr.getFormatString();
            }
        } else {
            FormatRecord tfr = _useFileFormatsForBuiltinIndexes
                    ? _customFormatRecords.get(Integer.valueOf(formatIndex)) : null;
            format = tfr != null ? tfr.getFormatString() : HSSFDataFormat.getBuiltinFormat((short) formatIndex);
        }
        return format;
    }

    /**
     * Returns the format string, eg $##.##, used by your cell
     *
     * @param cell the cell
     *
     * @return the format string
     */
    public String getFormatString(CellValueRecordInterface cell) {
        int formatIndex = getFormatIndex(cell);
        if (formatIndex == -1) {
            // Not found
            return null;
        }
        return getFormatString(formatIndex);
    }

    /**
     * Returns the index of the format string, used by your cell, or -1 if none found
     *
     * @param cell the cell
     *
     * @return the index of the format string
     */
    public int getFormatIndex(CellValueRecordInterface cell) {
        ExtendedFormatRecord xfr = _xfRecords.get(cell.getXFIndex());
        if (xfr == null) {
            LOG.atError().log("Cell {},{} uses XF with index {}, but we don't have that", box(cell.getRow()),box(cell.getColumn()),box(cell.getXFIndex()));
            return -1;
        }
        return xfr.getFormatIndex();
    }
}
