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

package org.apache.poi.ss.formula;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.TreeSet;

import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.logging.log4j.message.SimpleMessage;
import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.formula.CollaboratingWorkbooksEnvironment.WorkbookNotFoundException;
import org.apache.poi.ss.formula.EvaluationWorkbook.ExternalSheet;
import org.apache.poi.ss.formula.atp.AnalysisToolPak;
import org.apache.poi.ss.formula.eval.*;
import org.apache.poi.ss.formula.function.FunctionMetadataRegistry;
import org.apache.poi.ss.formula.functions.*;
import org.apache.poi.ss.formula.ptg.*;
import org.apache.poi.ss.formula.udf.AggregatingUDFFinder;
import org.apache.poi.ss.formula.udf.UDFFinder;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.util.CellRangeAddressBase;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.util.Internal;

import static org.apache.logging.log4j.util.Unbox.box;

/**
 * Evaluates formula cells.
 * <p>
 * For performance reasons, this class keeps a cache of all previously calculated intermediate
 * cell values.  Be sure to call {@link #clearAllCachedResultValues()} if any workbook cells are changed between
 * calls to evaluate~ methods on this class.
 */
@Internal
public final class WorkbookEvaluator {

    private static final Logger LOG = PoiLogManager.getLogger(WorkbookEvaluator.class);

    private static final int FUNCTION_INDEX_LOOKUP = 28;
    private static final int FUNCTION_INDEX_LINEST = 49;
    private static final int FUNCTION_INDEX_TREND = 50;
    private static final int FUNCTION_INDEX_LOGEST = 51;
    private static final int FUNCTION_INDEX_GROWTH = 52;

    private final EvaluationWorkbook _workbook;
    private EvaluationCache _cache;
    /**
     * part of cache entry key (useful when evaluating multiple workbooks)
     */
    private int _workbookIx;

    private final IEvaluationListener _evaluationListener;
    private final Map<EvaluationSheet, Integer> _sheetIndexesBySheet;
    private final Map<String, Integer> _sheetIndexesByName;
    private CollaboratingWorkbooksEnvironment _collaboratingWorkbookEnvironment;
    private final IStabilityClassifier _stabilityClassifier;
    private final AggregatingUDFFinder _udfFinder;

    private boolean _ignoreMissingWorkbooks;

    /**
     * whether print detailed messages about the next formula evaluation
     */
    private boolean dbgEvaluationOutputForNextEval;

    // special logger for formula evaluation output (because of possibly very large output)
    private static final Logger EVAL_LOG = PoiLogManager.getLogger("POI.FormulaEval");
    // current indent level for evaluation; negative value for no output
    private int dbgEvaluationOutputIndent = -1;

    /**
     * @param udfFinder pass {@code null} for default (AnalysisToolPak only)
     */
    public WorkbookEvaluator(EvaluationWorkbook workbook, IStabilityClassifier stabilityClassifier, UDFFinder udfFinder) {
        this(workbook, null, stabilityClassifier, udfFinder);
    }

    /* package */ WorkbookEvaluator(EvaluationWorkbook workbook, IEvaluationListener evaluationListener,
                                    IStabilityClassifier stabilityClassifier, UDFFinder udfFinder) {
        _workbook = workbook;
        _evaluationListener = evaluationListener;
        _cache = new EvaluationCache(evaluationListener);
        _sheetIndexesBySheet = new IdentityHashMap<>();
        _sheetIndexesByName = new IdentityHashMap<>();
        _collaboratingWorkbookEnvironment = CollaboratingWorkbooksEnvironment.EMPTY;
        _workbookIx = 0;
        _stabilityClassifier = stabilityClassifier;

        AggregatingUDFFinder defaultToolkit = // workbook can be null in unit tests
                workbook == null ? null : (AggregatingUDFFinder) workbook.getUDFFinder();
        if (defaultToolkit != null && udfFinder != null) {
            defaultToolkit.add(udfFinder);
        }
        _udfFinder = defaultToolkit;
    }

    /**
     * also for debug use. Used in toString methods
     */
    /* package */ String getSheetName(int sheetIndex) {
        return _workbook.getSheetName(sheetIndex);
    }

    /* package */ EvaluationSheet getSheet(int sheetIndex) {
        return _workbook.getSheet(sheetIndex);
    }

    /* package */ EvaluationWorkbook getWorkbook() {
        return _workbook;
    }

    /* package */ EvaluationName getName(String name, int sheetIndex) {
        return _workbook.getName(name, sheetIndex);
    }

    /* package */ void attachToEnvironment(CollaboratingWorkbooksEnvironment collaboratingWorkbooksEnvironment, EvaluationCache cache, int workbookIx) {
        _collaboratingWorkbookEnvironment = collaboratingWorkbooksEnvironment;
        _cache = cache;
        _workbookIx = workbookIx;
    }

    /* package */ CollaboratingWorkbooksEnvironment getEnvironment() {
        return _collaboratingWorkbookEnvironment;
    }

    /**
     * Discards the current workbook environment and attaches to the default 'empty' environment.
     * Also resets evaluation cache.
     */
    /* package */ void detachFromEnvironment() {
        _collaboratingWorkbookEnvironment = CollaboratingWorkbooksEnvironment.EMPTY;
        _cache = new EvaluationCache(_evaluationListener);
        _workbookIx = 0;
    }

    /**
     * @return the evaluator for another workbook which is part of the same {@link CollaboratingWorkbooksEnvironment}
     */
    /* package */ WorkbookEvaluator getOtherWorkbookEvaluator(String workbookName) throws WorkbookNotFoundException {
        return _collaboratingWorkbookEnvironment.getWorkbookEvaluator(workbookName);
    }

    /**
     * @return a new tracker backed by this evaluator's cache, for building an
     *         {@link OperationEvaluationContext}
     */
    /* package */ EvaluationTracker createEvaluationTracker() {
        return new EvaluationTracker(_cache);
    }

    /* package */ IEvaluationListener getEvaluationListener() {
        return _evaluationListener;
    }

    /**
     * Should be called whenever there are changes to input cells in the evaluated workbook.
     * Failure to call this method after changing cell values will cause incorrect behaviour
     * of the evaluate~ methods of this class
     */
    public void clearAllCachedResultValues() {
        _cache.clear();
        _sheetIndexesBySheet.clear();
        _workbook.clearAllCachedResultValues();
    }

    /**
     * Should be called to tell the cell value cache that the specified (value or formula) cell
     * has changed.
     */
    public void notifyUpdateCell(EvaluationCell cell) {
        int sheetIndex = getSheetIndex(cell.getSheet());
        _cache.notifyUpdateCell(_workbookIx, sheetIndex, cell);
        // cell.getSheet() may be a throw-away wrapper created just for this call, so tell the
        // sheet instance the evaluator actually reads from (it may cache the parsed formula)
        _workbook.getSheet(sheetIndex).notifyUpdateCell(cell.getRowIndex(), cell.getColumnIndex());
    }

    /**
     * Should be called to tell the cell value cache that the specified cell has just been
     * deleted.
     */
    public void notifyDeleteCell(EvaluationCell cell) {
        int sheetIndex = getSheetIndex(cell.getSheet());
        _cache.notifyDeleteCell(_workbookIx, sheetIndex, cell);
        // cell.getSheet() may be a throw-away wrapper created just for this call, so tell the
        // sheet instance the evaluator actually reads from to drop any cached wrapper as well
        _workbook.getSheet(sheetIndex).notifyDeleteCell(cell.getRowIndex(), cell.getColumnIndex());
    }

    private int getSheetIndex(EvaluationSheet sheet) {
        Integer result = _sheetIndexesBySheet.get(sheet);
        if (result == null) {
            int sheetIndex = _workbook.getSheetIndex(sheet);
            if (sheetIndex < 0) {
                throw new IllegalStateException("Specified sheet from a different book");
            }
            result = sheetIndex;
            _sheetIndexesBySheet.put(sheet, result);
        }
        return result;
    }

    public ValueEval evaluate(EvaluationCell srcCell) {
        int sheetIndex = getSheetIndex(srcCell.getSheet());
        return evaluateAny(srcCell, sheetIndex, srcCell.getRowIndex(), srcCell.getColumnIndex(), new EvaluationTracker(_cache));
    }

    /**
     * Case-insensitive.
     *
     * @return -1 if sheet with specified name does not exist
     */
    /* package */ int getSheetIndex(String sheetName) {
        Integer result = _sheetIndexesByName.get(sheetName);
        if (result == null) {
            int sheetIndex = _workbook.getSheetIndex(sheetName);
            if (sheetIndex < 0) {
                return -1;
            }
            result = sheetIndex;
            _sheetIndexesByName.put(sheetName, result);
        }
        return result;
    }

    /* package */ int getSheetIndexByExternIndex(int externSheetIndex) {
        return _workbook.convertFromExternSheetIndex(externSheetIndex);
    }


    /**
     * @return never {@code null}, never {@link BlankEval}
     */
    private ValueEval evaluateAny(EvaluationCell srcCell, int sheetIndex,
                                  int rowIndex, int columnIndex, EvaluationTracker tracker) {
        return evaluateAny(srcCell, sheetIndex, rowIndex, columnIndex, tracker,
                shouldCellDependencyBeRecorded(sheetIndex, rowIndex, columnIndex));
    }

    /** avoid tracking dependencies to cells that have constant definition */
    private boolean shouldCellDependencyBeRecorded(int sheetIndex, int rowIndex, int columnIndex) {
        return _stabilityClassifier == null || !_stabilityClassifier.isCellFinal(sheetIndex, rowIndex, columnIndex);
    }

    /**
     * @return never {@code null}, never {@link BlankEval}
     */
    private ValueEval evaluateAny(EvaluationCell srcCell, int sheetIndex, int rowIndex, int columnIndex,
                                  EvaluationTracker tracker, boolean shouldCellDependencyBeRecorded) {

        if (srcCell == null || srcCell.getCellType() != CellType.FORMULA) {
            ValueEval result = getValueFromNonFormulaCell(srcCell);
            if (tracker != null) {
                // the value is cached for the next reader either way; whether the formulas reading
                // it are registered for invalidation is what the stability classifier decides
                tracker.acceptPlainValueDependency(_workbook, _workbookIx, sheetIndex, rowIndex, columnIndex, result,
                        shouldCellDependencyBeRecorded);
            }
            return result;
        }

        FormulaCellCacheEntry cce = _cache.getOrCreateFormulaCellEntry(srcCell);
        if (shouldCellDependencyBeRecorded || cce.isInputSensitive()) {
            tracker.acceptFormulaDependency(cce);
        }
        ValueEval cached = cce.getValue();
        if (cached != null) {
            if (_evaluationListener != null) {
                _evaluationListener.onCacheHit(sheetIndex, rowIndex, columnIndex, cached);
            }
            return cached;
        }
        return tracker.evaluate(cce,
                () -> evaluateFormulaCell(srcCell, cce, sheetIndex, rowIndex, columnIndex, tracker));
    }

    /**
     * Evaluates a formula cell that has no cached value.
     *
     * @return never {@code null}, never {@link BlankEval}
     */
    private ValueEval evaluateFormulaCell(EvaluationCell srcCell, FormulaCellCacheEntry cce, int sheetIndex,
                                          int rowIndex, int columnIndex, EvaluationTracker tracker) {
        IEvaluationListener evalListener = _evaluationListener;
        ValueEval result;
        if (!tracker.startEvaluate(cce)) {
            return ErrorEval.CIRCULAR_REF_ERROR;
        }

        try {

            Ptg[] ptgs = _workbook.getFormulaTokens(srcCell);
            OperationEvaluationContext ec = new OperationEvaluationContext
                    (this, _workbook, sheetIndex, rowIndex, columnIndex, tracker);
            if (evalListener == null) {
                result = evaluateFormula(ec, ptgs);
            } else {
                evalListener.onStartEvaluate(srcCell, cce);
                result = evaluateFormula(ec, ptgs);
                evalListener.onEndEvaluate(cce, result);
            }

            tracker.updateCacheResult(result);
        } catch (NotImplementedException e) {
            throw addExceptionInfo(e, sheetIndex, rowIndex, columnIndex);
        } catch (RuntimeException re) {
            if (re.getCause() instanceof WorkbookNotFoundException && _ignoreMissingWorkbooks) {
                LOG.atInfo().log("{} - Continuing with cached value!", re.getCause().getMessage());
                result = switch (srcCell.getCachedFormulaResultType()) {
                    case NUMERIC -> new NumberEval(srcCell.getNumericCellValue());
                    case STRING -> new StringEval(srcCell.getStringCellValue());
                    case BLANK -> BlankEval.instance;
                    case BOOLEAN -> BoolEval.valueOf(srcCell.getBooleanCellValue());
                    case ERROR -> ErrorEval.valueOf(srcCell.getErrorCellValue());
                    default ->
                            throw new IllegalStateException("Unexpected cell type '" + srcCell.getCellType() + "' found!");
                };
            } else {
                throw re;
            }
        } finally {
            tracker.endEvaluate(cce);
        }
        if (LOG.isDebugEnabled()) {
            // guarded so no capturing lambda is allocated per evaluated cell when debug is off
            String sheetName = getSheetName(sheetIndex);
            CellReference cr = new CellReference(rowIndex, columnIndex);
            LOG.debug("Evaluated {}!{} to {}", sheetName, cr.formatAsString(), result);
        }
        // Usually (result === cce.getValue())
        // But sometimes: (result==ErrorEval.CIRCULAR_REF_ERROR, cce.getValue()==null)
        // When circular references are detected, the cache entry is only updated for
        // the top evaluation frame
        return result;
    }

    /**
     * Adds the current cell reference to the exception for easier debugging.
     * Would be nice to get the formula text as well, but that seems to require
     * too much digging around and casting to get the FormulaRenderingWorkbook.
     */
    private NotImplementedException addExceptionInfo(NotImplementedException inner, int sheetIndex, int rowIndex, int columnIndex) {

        try {
            String sheetName = _workbook.getSheetName(sheetIndex);
            CellReference cr = new CellReference(sheetName, rowIndex, columnIndex, false, false);
            String msg = "Error evaluating cell " + cr.formatAsString();
            return new NotImplementedException(msg, inner);
        } catch (Exception e) {
            // avoid bombing out during exception handling
            LOG.atError().withThrowable(e).log("Can't add exception info");
            return inner; // preserve original exception
        }
    }

    /**
     * Gets the value from a non-formula cell.
     *
     * @param cell may be {@code null}
     * @return {@link BlankEval} if cell is {@code null} or blank, never {@code null}
     */
    /* package */
    static ValueEval getValueFromNonFormulaCell(EvaluationCell cell) {
        if (cell == null) {
            return BlankEval.instance;
        }
        CellType cellType = cell.getCellType();
        return switch (cellType) {
            case NUMERIC -> new NumberEval(cell.getNumericCellValue());
            case STRING -> new StringEval(cell.getStringCellValue());
            case BOOLEAN -> BoolEval.valueOf(cell.getBooleanCellValue());
            case BLANK -> BlankEval.instance;
            case ERROR -> ErrorEval.valueOf(cell.getErrorCellValue());
            default -> throw new IllegalStateException("Unexpected cell type (" + cellType + ")");
        };

    }


    /**
     * Evaluates the given formula tokens in the given context.
     *
     * <p>This is the low-level interpreter entry point: it does not consult or
     * update the result cache, nor does it record dependencies. It is public so
     * that custom {@link EvaluationWorkbook} implementations can evaluate parsed
     * formulas that are not attached to a cell (see
     * {@link FormulaParser#parse(String, FormulaParsingWorkbook, FormulaType, int, int)}).</p>
     *
     * @param ec the evaluation context (identifies the workbook, sheet and source cell position)
     * @param ptgs the parsed formula tokens
     * @return the result of the evaluation, never {@code null}
     */
    @Internal
    public ValueEval evaluateFormula(OperationEvaluationContext ec, Ptg[] ptgs) {

        String dbgIndentStr = "";        // always init. to non-null just for defensive avoiding NPE
        if (dbgEvaluationOutputForNextEval) {
            // first evaluation call when output is desired, so iit. this evaluator instance
            dbgEvaluationOutputIndent = 1;
        }
        if (dbgEvaluationOutputIndent > 0) {
            // init. indent string to needed spaces (create as substring from very long space-only string;
            // limit indentation for deep recursions)
            dbgIndentStr = "                                                                                                    ";
            dbgIndentStr = dbgIndentStr.substring(0, Math.min(dbgIndentStr.length(), dbgEvaluationOutputIndent * 2));
            String finalDbgIndentStr = dbgIndentStr;
            EVAL_LOG.atWarn().log(() -> {
                String message = finalDbgIndentStr
                        + "- evaluateFormula('" + ec.getRefEvaluatorForCurrentSheet().getSheetNameRange()
                        + "'/" + new CellReference(ec.getRowIndex(), ec.getColumnIndex()).formatAsString()
                        + "): " + Arrays.toString(ptgs).replace("\\Qorg.apache.poi.ss.formula.ptg.\\E", "");
                return new SimpleMessage(message);
            });
            dbgEvaluationOutputIndent++;
        }

        EvaluationSheet evalSheet = ec.getWorkbook().getSheet(ec.getSheetIndex());
        EvaluationCell evalCell = evalSheet.getCell(ec.getRowIndex(), ec.getColumnIndex());

        // a plain deque rather than java.util.Stack: that one is a synchronized Vector, and every
        // token of every formula pushes and pops here
        ArrayDeque<ValueEval> stack = new ArrayDeque<>();
        // for each token, whether its value ends up in an ArrayMode function; worked out on the
        // first operation with an area operand, as most formulas never need it
        ArrayModes arrayModes = null;
        for (int i = 0, iSize = ptgs.length; i < iSize; i++) {
            // since we don't know how to handle these yet :(
            Ptg ptg = ptgs[i];
            if (dbgEvaluationOutputIndent > 0) {
                EVAL_LOG.atInfo().log("{}  * ptg {}: {}, stack: {}", dbgIndentStr, box(i), ptg, stack);
            }
            if (ptg instanceof AttrPtg attrPtg) {
                if (attrPtg.isSum()) {
                    // Excel prefers to encode 'SUM()' as a tAttr token, but this evaluator
                    // expects the equivalent function token
                    ptg = FuncVarPtg.SUM;
                }
                if ((attrPtg.isOptimizedChoose() || attrPtg.isOptimizedIf()) && ArrayEvaluator.isArray(stack.peek())) {
                    // there may be a different branch for each value
                    if (arrayModes == null) {
                        arrayModes = new ArrayModes(ptgs);
                    }
                    arrayModes.setArrayMode(i);
                    continue;
                }
                if (attrPtg.isOptimizedChoose()) {
                    ValueEval arg0 = stack.pop();
                    int[] jumpTable = attrPtg.getJumpTable();
                    int dist;
                    int nChoices = jumpTable.length;
                    try {
                        int switchIndex = Choose.evaluateFirstArg(arg0, ec.getRowIndex(), ec.getColumnIndex());
                        if (switchIndex < 1 || switchIndex > nChoices) {
                            stack.push(ErrorEval.VALUE_INVALID);
                            dist = attrPtg.getChooseFuncOffset() + 4; // +4 for tFuncFar(CHOOSE)
                        } else {
                            dist = jumpTable[switchIndex - 1];
                        }
                    } catch (EvaluationException e) {
                        stack.push(e.getErrorEval());
                        dist = attrPtg.getChooseFuncOffset() + 4; // +4 for tFuncFar(CHOOSE)
                    }
                    // Encoded dist for tAttrChoose includes size of jump table, but
                    // countTokensToBeSkipped() does not (it counts whole tokens).
                    dist -= nChoices * 2 + 2; // subtract jump table size
                    i += countTokensToBeSkipped(ptgs, i, dist);
                    continue;
                }
                if (attrPtg.isOptimizedIf()) {
                    if (arrayModes == null) {
                        arrayModes = new ArrayModes(ptgs);
                    }
                    // the shortcut evaluates the condition as a single value and only one branch;
                    // an IF whose result feeds an ArrayMode function (as in an array formula) is
                    // evaluated element-wise by IfFunc instead, with all its arguments
                    if (!evalCell.isPartOfArrayFormulaGroup() && !arrayModes.arrayMode[i]) {
                        ValueEval arg0 = stack.pop();
                        boolean evaluatedPredicate;

                        try {
                            evaluatedPredicate = IfFunc.evaluateFirstArg(arg0, ec.getRowIndex(), ec.getColumnIndex());
                        } catch (EvaluationException e) {
                            stack.push(e.getErrorEval());
                            int dist = attrPtg.getData();
                            i += countTokensToBeSkipped(ptgs, i, dist);
                            attrPtg = (AttrPtg) ptgs[i];
                            dist = attrPtg.getData() + 1;
                            i += countTokensToBeSkipped(ptgs, i, dist);
                            continue;
                        }
                        if (evaluatedPredicate) {
                            // nothing to skip - true param follows
                        } else {
                            int dist = attrPtg.getData();
                            i += countTokensToBeSkipped(ptgs, i, dist);
                            Ptg nextPtg = ptgs[i + 1];
                            if (ptgs[i] instanceof AttrPtg && nextPtg instanceof FuncVarPtg fvp &&
                                    // in order to verify that there is no third param, we need to check
                                    // if we really have the IF next or some other FuncVarPtg as third param, e.g. ROW()/COLUMN()!
                                    fvp.getFunctionIndex() == FunctionMetadataRegistry.FUNCTION_INDEX_IF) {
                                // this is an if statement without a false param (as opposed to MissingArgPtg as the false param)
                                //i++;
                                stack.push(arg0);
                                stack.push(BoolEval.FALSE);
                            }
                        }
                    }
                    continue;
                }
                if (attrPtg.isSkip() && !evalCell.isPartOfArrayFormulaGroup()
                        && !(arrayModes != null && arrayModes.arrayMode[i])) {
                    int dist = attrPtg.getData() + 1;
                    i += countTokensToBeSkipped(ptgs, i, dist);
                    if (stack.peek() == MissingArgEval.instance) {
                        stack.pop();
                        stack.push(BlankEval.instance);
                    }
                    continue;
                }
            }
            if (ptg instanceof ControlPtg) {
                // skip Parentheses, Attr, etc
                continue;
            }
            if (ptg instanceof MemFuncPtg || ptg instanceof MemAreaPtg) {
                // can ignore, rest of tokens for this expression are in OK RPN order
                continue;
            }
            if (ptg instanceof MemErrPtg) {
                continue;
            }

            if (ptg instanceof UnionPtg) {
                ValueEval v2 = stack.pop();
                ValueEval v1 = stack.pop();
                stack.push(new RefListEval(v1, v2));
                continue;
            }

            ValueEval opResult;
            if (ptg instanceof OperationPtg optg) {
                int numops = optg.getNumberOfOperands();
                ValueEval[] ops = new ValueEval[numops];

                // storing the ops in reverse order since they are popping
                boolean areaArg = false; // whether one of the operands is an area
                for (int j = numops - 1; j >= 0; j--) {
                    ValueEval p = stack.pop();
                    ops[j] = p;
                    if (p instanceof AreaEval) {
                        areaArg = true;
                    }
                }

                if (areaArg) {
                    if (arrayModes == null) {
                        arrayModes = new ArrayModes(ptgs);
                    }
                    ec.setArrayMode(arrayModes.arrayMode[i]);
                }

//                logDebug("invoke " + operation + " (nAgs=" + numops + ")");
                opResult = OperationEvaluatorFactory.evaluate(optg, ops, ec);
                if (opResult instanceof StringEval text
                        && text.getStringValue().length() > FormulaEvaluationLimits.getMaxTextLength()) {
                    // whichever the operator or function: no text longer than the limit is passed on
                    opResult = ErrorEval.VALUE_INVALID;
                }

                ec.setArrayMode(false);

            } else {
                opResult = getEvalForPtg(ptg, ec);
            }
            if (opResult == null) {
                throw new IllegalStateException("Evaluation result must not be null");
            }
//            logDebug("push " + opResult);
            stack.push(opResult);
            if (dbgEvaluationOutputIndent > 0) {
                EVAL_LOG.atInfo().log("{}    = {}", dbgIndentStr, opResult);
            }
        }

        ValueEval value = stack.pop();
        if (!stack.isEmpty()) {
            throw new IllegalStateException("evaluation stack not empty");
        }

        ValueEval result;

        if (ec.isSingleValue()) {
            result = dereferenceResult(value, ec);
        } else {
            result = value;
        }

        if (dbgEvaluationOutputIndent > 0) {
            EVAL_LOG.atInfo().log("{}finished eval of {}: {}", dbgIndentStr, new CellReference(ec.getRowIndex(), ec.getColumnIndex()).formatAsString(), result);
            dbgEvaluationOutputIndent--;
            if (dbgEvaluationOutputIndent == 1) {
                // this evaluation is done, reset indent to stop logging
                dbgEvaluationOutputIndent = -1;
            }
        } // if
        return result;

    }

    /**
     * Works out, for every token of a formula, whether the value it produces ends up (possibly via
     * enclosing operators or functions) as an argument of a function that evaluates its arguments
     * in array mode (an {@link ArrayMode} function such as SUMPRODUCT, INDEX or XLOOKUP, or one with an
     * argument that is an array, such as MMULT). An
     * operator with an area operand is then evaluated element-wise instead of being reduced to
     * the single value for the formula's row.
     * <p>
     * One pass over the RPN tokens replays the stack structurally to find the consumer of every
     * value, then the answer flows from each consumer to its operands. User-defined (and
     * "future") functions are called through {@link FuncVarPtg}s with the external function
     * index; their name is the first operand, a name token that is resolved without evaluating
     * anything.
     *
     * The flag of a {@code tAttrIf}/{@code tAttrSkip} token is that of the {@code IF} it belongs
     * to: set when the IF's result feeds an ArrayMode function, in which case the evaluator must
     * not take the single-value shortcut but evaluate the IF element-wise with all its arguments.
     *
     * @return one flag per token; only the flags of {@link OperationPtg}s and IF attribute tokens are used
     */
    /* package */ boolean[] findArrayModeOperands(Ptg[] ptgs) {
        return new ArrayModes(ptgs).arrayMode;
    }

    /**
     * The result of {@link #findArrayModeOperands(Ptg[])}
     */
    private final class ArrayModes {
        private final boolean[] arrayMode;
        /** for tAttrIf, tAttrChoose and tAttrSkip tokens, the index of the function, otherwise -1 */
        private final int[] attrFunction;

        ArrayModes(Ptg[] ptgs) {
            int n = ptgs.length;
            int[] consumer = new int[n];
            Arrays.fill(consumer, -1);
            int[] attrOperand = new int[n]; // for the attribute tokens: the operand just pushed
            Arrays.fill(attrOperand, -1);
            // whether the value of a token is an argument that is evaluated in array mode
            boolean[] arrayArgument = new boolean[n];
            int[] producers = new int[n]; // stack of the tokens whose values are on the evaluation stack
            int sp = 0;
            for (int k = 0; k < n; k++) {
                Ptg ptg = ptgs[k];
                int numops;
                boolean function = false;
                if (ptg instanceof AttrPtg attrPtg) {
                    if ((attrPtg.isOptimizedIf() || attrPtg.isOptimizedChoose() || attrPtg.isSkip()) && sp > 0) {
                        attrOperand[k] = producers[sp - 1];
                    }
                    if (!attrPtg.isSum()) {
                        continue;
                    }
                    numops = 1; // tAttrSum stands for SUM(), which is not an ArrayMode function
                } else if (ptg instanceof ControlPtg || ptg instanceof MemFuncPtg || ptg instanceof MemAreaPtg
                        || ptg instanceof MemErrPtg) {
                    continue;
                } else if (ptg instanceof OperationPtg optg) {
                    numops = optg.getNumberOfOperands();
                    function = optg instanceof AbstractFunctionPtg;
                } else {
                    producers[sp++] = k;
                    continue;
                }
                int first = Math.max(0, sp - numops);
                for (int j = first; j < sp; j++) {
                    consumer[producers[j]] = k;
                }
                if (function && first < sp) {
                    AbstractFunctionPtg fptg = (AbstractFunctionPtg) ptg;
                    boolean all = isArrayModeFunction(fptg, ptgs[producers[first]]);
                    for (int j = first; j < sp; j++) {
                        arrayArgument[producers[j]] = all || isArrayParameter(fptg, j - first);
                    }
                }
                sp = first;
                producers[sp++] = k;
            }
            arrayMode = new boolean[n];
            attrFunction = new int[n];
            // consumers come after their operands, so walking backwards has each consumer's flag ready
            for (int k = n - 1; k >= 0; k--) {
                int c = consumer[k];
                if (c >= 0) {
                    arrayMode[k] = arrayArgument[k] || arrayMode[c];
                }
                attrFunction[k] = attrOperand[k] < 0 ? -1 : consumer[attrOperand[k]];
                if (attrFunction[k] >= 0) {
                    // the attribute belongs to the function consuming that operand - an IF, unless the
                    // skip is part of a CHOOSE, whose jumps must stay as they are
                    int fn = attrFunction[k];
                    arrayMode[k] = arrayMode[fn] && ptgs[fn] instanceof FuncVarPtg fvp
                            && fvp.getFunctionIndex() == FunctionMetadataRegistry.FUNCTION_INDEX_IF;
                }
            }
        }

        /**
         * Evaluates the IF or CHOOSE of an attribute token in array mode, because what it depends on is an array
         */
        void setArrayMode(int attr) {
            int function = attrFunction[attr];
            arrayMode[function] = true;
            for (int k = attr; k < function; k++) {
                if (attrFunction[k] == function) {
                    arrayMode[k] = true;
                }
            }
        }
    }

    /**
     * @return whether the argument of a built-in function is an array according to the function's metadata, or also
     * because Excel evaluates the function without having to make the formula an array formula
     */
    private static boolean isArrayParameter(AbstractFunctionPtg fptg, int index) {
        int functionIndex = fptg.getFunctionIndex();
        return switch (functionIndex) {
            case FunctionMetadataRegistry.FUNCTION_INDEX_EXTERNAL -> false;
            case FUNCTION_INDEX_LOOKUP -> index > 0;
            case FUNCTION_INDEX_LINEST, FUNCTION_INDEX_TREND, FUNCTION_INDEX_LOGEST, FUNCTION_INDEX_GROWTH -> true;
            default -> fptg.getParameterClass(index) == Ptg.CLASS_ARRAY;
        };
    }

    private boolean isArrayModeFunction(AbstractFunctionPtg fptg, Ptg firstOperand) {
        int functionIndex = fptg.getFunctionIndex();
        Object func;
        if (functionIndex == FunctionMetadataRegistry.FUNCTION_INDEX_EXTERNAL) {
            String name = localFunctionName(firstOperand);
            func = name == null ? null : findUserDefinedFunction(name);
        } else {
            func = FunctionEval.getBasicFunctionOrNull(functionIndex);
        }
        return func instanceof ArrayMode;
    }

    /**
     * @return the function name a name token of this workbook stands for (the way its evaluation
     * would yield a {@link FunctionNameEval}), or {@code null} if it is a defined name, refers
     * to another workbook, or is not a name token at all
     */
    private String localFunctionName(Ptg token) {
        if (token instanceof NamePtg namePtg) {
            EvaluationName name = _workbook.getName(namePtg);
            return name != null && name.isFunctionName() ? name.getNameText() : null;
        }
        if (token instanceof NameXPxg nameXPxg) {
            ExternalSheet externSheet = _workbook.getExternalSheet(nameXPxg.getSheetName(), null,
                    nameXPxg.getExternalWorkbookNumber());
            if (externSheet != null && externSheet.getWorkbookName() != null) {
                return null;
            }
            int sheetIndex = nameXPxg.getSheetName() == null ? -1 : _workbook.getSheetIndex(nameXPxg.getSheetName());
            return _workbook.getName(nameXPxg.getNameName(), sheetIndex) == null ? nameXPxg.getNameName() : null;
        }
        if (token instanceof NameXPtg nameXPtg) {
            ExternalSheet externSheet = _workbook.getExternalSheet(nameXPtg.getSheetRefIndex());
            if (externSheet != null && externSheet.getWorkbookName() != null) {
                return null;
            }
            String name = _workbook.resolveNameXText(nameXPtg);
            int sheetNameAt = name.indexOf('!');
            EvaluationName evalName = sheetNameAt > -1
                    ? _workbook.getName(name.substring(sheetNameAt + 1), _workbook.getSheetIndex(name.substring(0, sheetNameAt)))
                    : _workbook.getName(name, -1);
            return evalName == null ? name : null;
        }
        return null;
    }

    /**
     * Calculates the number of tokens that the evaluator should skip upon reaching a tAttrSkip.
     *
     * @return the number of tokens (starting from {@code startIndex+1}) that need to be skipped
     * to achieve the specified {@code distInBytes} skip distance.
     */
    private static int countTokensToBeSkipped(Ptg[] ptgs, int startIndex, int distInBytes) {
        int remBytes = distInBytes;
        int index = startIndex;
        while (remBytes != 0) {
            index++;
            if (index >= ptgs.length) {
                throw new IllegalStateException("Skip distance too far (ran out of formula tokens).");
            }
            remBytes -= ptgs[index].getSize();
            if (remBytes < 0) {
                throw new IllegalStateException("Bad skip distance (wrong token size calculation).");
            }
        }
        return index - startIndex;
    }

    /**
     * Dereferences a single value from any AreaEval or RefEval evaluation
     * result. If the supplied evaluationResult is just a plain value, it is
     * returned as-is.
     *
     * @return a {@link NumberEval}, {@link StringEval}, {@link BoolEval}, or
     * {@link ErrorEval}. Never {@code null}. {@link BlankEval} is
     * converted to {@link NumberEval#ZERO}
     */
    private static ValueEval dereferenceResult(ValueEval evaluationResult, OperationEvaluationContext ec) {
        ValueEval value;

        if (ec == null) {
            throw new IllegalArgumentException("OperationEvaluationContext ec is null");
        }
        if (ec.getWorkbook() == null) {
            throw new IllegalArgumentException("OperationEvaluationContext ec.getWorkbook() is null");
        }

        EvaluationSheet evalSheet = ec.getWorkbook().getSheet(ec.getSheetIndex());
        EvaluationCell evalCell = evalSheet.getCell(ec.getRowIndex(), ec.getColumnIndex());

        if (evalCell != null && evalCell.isPartOfArrayFormulaGroup() && evaluationResult instanceof AreaEval ae) {
            value = OperandResolver.getElementFromArray(ae, evalCell);
        } else {
            value = dereferenceResult(evaluationResult, ec.getRowIndex(), ec.getColumnIndex());
        }
        if (value == BlankEval.instance) {
            // Note Excel behaviour here. A blank final value is converted to zero.
            return NumberEval.ZERO;
            // Formulas _never_ evaluate to blank.  If a formula appears to have evaluated to
            // blank, the actual value is empty string. This can be verified with ISBLANK().
        }

        return value;
    }

    /**
     * Dereferences a single value from any AreaEval or RefEval evaluation
     * result. If the supplied evaluationResult is just a plain value, it is
     * returned as-is.
     *
     * @return a {@link NumberEval}, {@link StringEval}, {@link BoolEval}, or
     * {@link ErrorEval}. Never {@code null}. {@link BlankEval} is
     * converted to {@link NumberEval#ZERO}
     */
    public static ValueEval dereferenceResult(ValueEval evaluationResult, int srcRowNum, int srcColNum) {
        ValueEval value;
        try {
            value = OperandResolver.getSingleValue(evaluationResult, srcRowNum, srcColNum);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
        if (value == BlankEval.instance) {
            // Note Excel behaviour here. A blank final value is converted to zero.
            return NumberEval.ZERO;
            // Formulas _never_ evaluate to blank.  If a formula appears to have evaluated to
            // blank, the actual value is empty string. This can be verified with ISBLANK().
        }
        return value;
    }


    /**
     * returns an appropriate Eval impl instance for the Ptg. The Ptg must be
     * one of: Area3DPtg, AreaPtg, ReferencePtg, Ref3DPtg, IntPtg, NumberPtg,
     * StringPtg, BoolPtg
     * <p>
     * special Note: OperationPtg subtypes cannot be passed here!
     */
    private ValueEval getEvalForPtg(Ptg ptg, OperationEvaluationContext ec) {
        //  consider converting all these (ptg instanceof XxxPtg) expressions to (ptg.getClass() == XxxPtg.class)

        if (ptg instanceof NamePtg namePtg) {
            // Named ranges, macro functions
            EvaluationName nameRecord = _workbook.getName(namePtg);
            return getEvalForNameRecord(nameRecord, ec);
        }
        if (ptg instanceof NameXPtg nameXPtg) {
            // Externally defined named ranges or macro functions
            return processNameEval(ec.getNameXEval(nameXPtg), ec);
        }
        if (ptg instanceof NameXPxg nameXPxg) {
            // Externally defined named ranges or macro functions
            return processNameEval(ec.getNameXEval(nameXPxg), ec);
        }

        if (ptg instanceof IntPtg intPtg) {
            return new NumberEval(intPtg.getValue());
        }
        if (ptg instanceof NumberPtg numberPtg) {
            double value = numberPtg.getValue();
            // the parser refuses a literal beyond the double range (e.g. 1E400), but a NumberPtg can be
            // built with such a value: Excel has no infinite numbers, so it cannot be a result
            return Double.isFinite(value) ? new NumberEval(value) : ErrorEval.NUM_ERROR;
        }
        if (ptg instanceof StringPtg stringPtg) {
            return new StringEval(stringPtg.getValue());
        }
        if (ptg instanceof BoolPtg boolPtg) {
            return BoolEval.valueOf(boolPtg.getValue());
        }
        if (ptg instanceof ErrPtg errPtg) {
            return ErrorEval.valueOf(errPtg.getErrorCode());
        }
        if (ptg instanceof MissingArgPtg) {
            return MissingArgEval.instance;
        }
        if (ptg instanceof AreaErrPtg || ptg instanceof RefErrorPtg
                || ptg instanceof DeletedArea3DPtg || ptg instanceof DeletedRef3DPtg) {
            return ErrorEval.REF_INVALID;
        }
        if (ptg instanceof Ref3DPtg ref3DPtg) {
            return ec.getRef3DEval(ref3DPtg);
        }
        if (ptg instanceof Ref3DPxg ref3DPxg) {
            return ec.getRef3DEval(ref3DPxg);
        }
        if (ptg instanceof Area3DPtg area3DPtg) {
            return ec.getArea3DEval(area3DPtg);
        }
        if (ptg instanceof Area3DPxg area3DPxg) {
            return ec.getArea3DEval(area3DPxg);
        }
        if (ptg instanceof RefPtg rptg) {
            return ec.getRefEval(rptg.getRow(), rptg.getColumn());
        }
        if (ptg instanceof AreaPtg aptg) {
            return ec.getAreaEval(aptg.getFirstRow(), aptg.getFirstColumn(), aptg.getLastRow(), aptg.getLastColumn());
        }

        if (ptg instanceof ArrayPtg aptg) {
            return ec.getAreaValueEval(0, 0, aptg.getRowCount() - 1, aptg.getColumnCount() - 1, aptg.getTokenArrayValues());
        }

        if (ptg instanceof UnknownPtg) {
            // POI uses UnknownPtg when the encoded Ptg array seems to be corrupted.
            // This seems to occur in very rare cases (e.g. unused name formulas in bug 44774, attachment 21790)
            // In any case, formulas are re-parsed before execution, so UnknownPtg should not get here
            throw new IllegalStateException("UnknownPtg not allowed");
        }
        if (ptg instanceof ExpPtg) {
            // ExpPtg is used for array formulas and shared formulas.
            // it is currently unsupported, and may not even get implemented here
            throw new IllegalStateException("ExpPtg currently not supported");
        }

        throw new IllegalStateException("Unexpected ptg class (" + ptg.getClass().getName() + ")");
    }

    private ValueEval processNameEval(ValueEval eval, OperationEvaluationContext ec) {
        if (eval instanceof ExternalNameEval ene) {
            EvaluationName name = ene.getName();
            return getEvalForNameRecord(name, ec);
        }
        return eval;
    }

    private ValueEval getEvalForNameRecord(EvaluationName nameRecord, OperationEvaluationContext ec) {
        if (nameRecord.isFunctionName()) {
            return new FunctionNameEval(nameRecord.getNameText());
        }
        if (nameRecord.hasFormula()) {
            return evaluateNameFormula(nameRecord.getNameDefinition(), ec);
        }

        throw new IllegalStateException("Don't know how to evaluate name '" + nameRecord.getNameText() + "'");
    }

    /**
     * YK: Used by OperationEvaluationContext to resolve indirect names.
     */
    /*package*/ ValueEval evaluateNameFormula(Ptg[] ptgs, OperationEvaluationContext ec) {
        if (ptgs.length == 1 && !(ptgs[0] instanceof FuncVarPtg)) {
            return getEvalForPtg(ptgs[0], ec);
        }

        OperationEvaluationContext anyValueContext = new OperationEvaluationContext(this, ec.getWorkbook(), ec.getSheetIndex(), ec.getRowIndex(), ec.getColumnIndex(),
                new EvaluationTracker(_cache, ec.getEvaluationTracker()), false);
        return evaluateFormula(anyValueContext, ptgs);
    }

    /**
     * Whether the formula of the given cell calls {@code SUBTOTAL} or {@code AGGREGATE}, so that an enclosing
     * one of these skips it. Working that out means looking at the cell's tokens, which for
     * XSSF means parsing its formula, so the answer is kept with the cell's cache entry and
     * forgotten when the cell is notified as changed.
     *
     * @param cell a formula cell
     * @since 6.0.0
     */
    /* package */ boolean isSubTotal(EvaluationCell cell) {
        FormulaCellCacheEntry cce = _cache.getOrCreateFormulaCellEntry(cell);
        Boolean known = cce.isSubTotal();
        if (known == null) {
            boolean subtotal = false;
            for (Ptg ptg : _workbook.getFormulaTokens(cell)) {
                if (ptg instanceof FuncVarPtg f && "SUBTOTAL".equals(f.getName()) || isAggregate(ptg)) {
                    subtotal = true;
                    break;
                }
            }
            known = subtotal;
            cce.setSubTotal(known);
        }
        return known;
    }

    private boolean isAggregate(Ptg ptg) {
        if (ptg instanceof NamePtg || ptg instanceof NameXPtg || ptg instanceof NameXPxg) {
            String name = localFunctionName(ptg);
            return name != null && findUserDefinedFunction(name) == Aggregate.instance;
        }
        return false;
    }

    /**
     * Used by the lazy ref evals whenever they need to get the value of a contained cell.
     */
    /* package */ ValueEval evaluateReference(
            EvaluationSheet sheet, int sheetIndex, int rowIndex,
            int columnIndex, EvaluationTracker tracker) {

        boolean shouldCellDependencyBeRecorded = shouldCellDependencyBeRecorded(sheetIndex, rowIndex, columnIndex);
        if (tracker != null) {
            // a plain cell that some formula already read is served from the cache without
            // touching the workbook again (the cache is kept in step by the notify* methods)
            ValueEval cached = tracker.getCachedPlainValue(_workbookIx, sheetIndex, rowIndex, columnIndex,
                    shouldCellDependencyBeRecorded);
            if (cached != null) {
                return cached;
            }
        }
        EvaluationCell cell = sheet.getCell(rowIndex, columnIndex);
        return evaluateAny(cell, sheetIndex, rowIndex, columnIndex, tracker, shouldCellDependencyBeRecorded);
    }

    public FreeRefFunction findUserDefinedFunction(String functionName) {
        return _udfFinder.findFunction(functionName);
    }

    /**
     * Evaluate a formula outside a cell value, e.g. conditional format rules or data validation expressions
     *
     * @param formula to evaluate
     * @param ref     defines the optional sheet and row/column base for the formula, if it is relative
     * @return value
     */
    public ValueEval evaluate(String formula, CellReference ref) {
        final String sheetName = ref == null ? null : ref.getSheetName();
        int sheetIndex;
        if (sheetName == null) {
            sheetIndex = -1; // workbook scope only
        } else {
            sheetIndex = getWorkbook().getSheetIndex(sheetName);
        }
        int rowIndex = ref == null ? -1 : ref.getRow();
        short colIndex = ref == null ? -1 : ref.getCol();
        final OperationEvaluationContext ec = new OperationEvaluationContext(
                this,
                getWorkbook(),
                sheetIndex,
                rowIndex,
                colIndex,
                new EvaluationTracker(_cache)
        );
        Ptg[] ptgs = FormulaParser.parse(formula, (FormulaParsingWorkbook) getWorkbook(), FormulaType.CELL, sheetIndex, rowIndex);
        return evaluateNameFormula(ptgs, ec);
    }

    /**
     * Some expressions need to be evaluated in terms of an offset from the top left corner of a region,
     * such as some data validation and conditional format expressions, when those constraints apply
     * to contiguous cells.  When a relative formula is used, it must be evaluated by shifting by the target
     * offset position relative to the top left of the range.
     * <p>
     * Returns a single value e.g. a cell formula result or boolean value for conditional formatting.
     *
     * @param formula The formula to evaluate
     * @param target  cell context for the operation
     * @param region  containing the cell
     * @return value
     * @throws IllegalArgumentException if target does not define a sheet name to evaluate the formula on.
     */
    public ValueEval evaluate(String formula, CellReference target, CellRangeAddressBase region) {
        return evaluate(formula, target, region, FormulaType.CELL);
    }

    /**
     * Some expressions need to be evaluated in terms of an offset from the top left corner of a region,
     * such as some data validation and conditional format expressions, when those constraints apply
     * to contiguous cells.  When a relative formula is used, it must be evaluated by shifting by the target
     * offset position relative to the top left of the range.
     * <p>
     * Returns a ValueEval that may be one or more values, such as the allowed values for a data validation constraint.
     *
     * @param formula The formula to evaluate
     * @param target  cell context for the operation
     * @param region  containing the cell
     * @return ValueEval for one or more values
     * @throws IllegalArgumentException if target does not define a sheet name to evaluate the formula on.
     */
    public ValueEval evaluateList(String formula, CellReference target, CellRangeAddressBase region) {
        return evaluate(formula, target, region, FormulaType.DATAVALIDATION_LIST);
    }

    private ValueEval evaluate(String formula, CellReference target, CellRangeAddressBase region, FormulaType formulaType) {
        final String sheetName = target == null ? null : target.getSheetName();
        if (sheetName == null) throw new IllegalArgumentException("Sheet name is required");

        final int sheetIndex = getWorkbook().getSheetIndex(sheetName);
        Ptg[] ptgs = FormulaParser.parse(formula, (FormulaParsingWorkbook) getWorkbook(), formulaType, sheetIndex, target.getRow());

        adjustRegionRelativeReference(ptgs, target, region);

        final OperationEvaluationContext ec = new OperationEvaluationContext(this, getWorkbook(), sheetIndex, target.getRow(), target.getCol(), new EvaluationTracker(_cache), formulaType.isSingleValue());
        return evaluateNameFormula(ptgs, ec);
    }

    /**
     * Adjust formula relative references by the offset between the start of the given region and the given target cell.
     * That is, treat the region top-left cell as "A1" for the purposes of evaluating relative reference components (row and/or column),
     * and further move references by the position of the target within the region.
     * <p>
     * {@code formula ref + range top-left + current cell range offset}
     * which simplifies to
     * {@code formula ref + current cell ref}
     *
     * @param target cell within the region to use.
     * @param region containing the cell, OR, for conditional format rules with multiple ranges, the region with the top-left-most cell
     * @return true if any Ptg references were shifted
     * @throws IndexOutOfBoundsException if the resulting shifted row/column indexes are over the document format limits
     * @throws IllegalArgumentException  if target is not within region.
     */
    private boolean adjustRegionRelativeReference(Ptg[] ptgs, CellReference target, CellRangeAddressBase region) {
        // region may not be the one that contains the target, if a conditional formatting rule applies to multiple regions

        int deltaRow = target.getRow() - region.getFirstRow();
        int deltaColumn = target.getCol() - region.getFirstColumn();

        boolean shifted = false;
        for (Ptg ptg : ptgs) {
            // base class for cell reference "things"
            if (ptg instanceof RefPtgBase ref) {
                // re-calculate cell references
                final SpreadsheetVersion version = _workbook.getSpreadsheetVersion();
                if (ref.isRowRelative() && deltaRow > 0) {
                    final int rowIndex = ref.getRow() + deltaRow;
                    if (rowIndex > version.getMaxRows()) {
                        throw new IndexOutOfBoundsException(version.name() + " files can only have " + version.getMaxRows() + " rows, but row " + rowIndex + " was requested.");
                    }
                    ref.setRow(rowIndex);
                    shifted = true;
                }
                if (ref.isColRelative() && deltaColumn > 0) {
                    final int colIndex = ref.getColumn() + deltaColumn;
                    if (colIndex > version.getMaxColumns()) {
                        throw new IndexOutOfBoundsException(version.name() + " files can only have " + version.getMaxColumns() + " columns, but column " + colIndex + " was requested.");
                    }
                    ref.setColumn(colIndex);
                    shifted = true;
                }
            }
        }
        return shifted;
    }

    /**
     * Whether to ignore missing references to external workbooks and
     * use cached formula results in the main workbook instead.
     * <p>
     * In some cases external workbooks referenced by formulas in the main workbook are not available.
     * With this method you can control how POI handles such missing references:
     * <ul>
     *     <li>by default ignoreMissingWorkbooks=false and POI throws {@link WorkbookNotFoundException}
     *     if an external reference cannot be resolved</li>
     *     <li>if ignoreMissingWorkbooks=true then POI uses cached formula result
     *     that already exists in the main workbook</li>
     * </ul>
     *
     * @param ignore whether to ignore missing references to external workbooks
     * @see <a href="https://issues.apache.org/bugzilla/show_bug.cgi?id=52575">Bug 52575 for details</a>
     */
    public void setIgnoreMissingWorkbooks(boolean ignore) {
        _ignoreMissingWorkbooks = ignore;
    }

    public boolean isIgnoreMissingWorkbooks() {
        return _ignoreMissingWorkbooks;
    }

    /**
     * Return a collection of functions that POI can evaluate
     *
     * @return names of functions supported by POI
     */
    public static Collection<String> getSupportedFunctionNames() {
        Collection<String> lst = new TreeSet<>();
        lst.addAll(FunctionEval.getSupportedFunctionNames());
        lst.addAll(AnalysisToolPak.getSupportedFunctionNames());
        return Collections.unmodifiableCollection(lst);
    }

    /**
     * Return a collection of functions that POI does not support
     *
     * @return names of functions NOT supported by POI
     */
    public static Collection<String> getNotSupportedFunctionNames() {
        Collection<String> lst = new TreeSet<>();
        lst.addAll(FunctionEval.getNotSupportedFunctionNames());
        lst.addAll(AnalysisToolPak.getNotSupportedFunctionNames());
        return Collections.unmodifiableCollection(lst);
    }

    /**
     * Register an ATP function in runtime.
     *
     * @param name the function name
     * @param func the function to register
     * @throws IllegalArgumentException if the function is unknown or already registered.
     * @since 3.8 beta6
     */
    public static void registerFunction(String name, FreeRefFunction func) {
        AnalysisToolPak.registerFunction(name, func);
    }

    /**
     * Register an ATP function in runtime.
     *
     * @param name the function name
     * @param func the function to register
     * @param force force registration even if the function is already registered or unknown to POI
     * @throws IllegalArgumentException if the function is unknown or already registered (and {@code force} is not true).
     * @see AnalysisToolPak#registerFunction(String, FreeRefFunction, boolean)
     * @since 6.1.0
     */
    public static void registerFunction(String name, FreeRefFunction func, boolean force) {
        AnalysisToolPak.registerFunction(name, func, force);
    }

    /**
     * Register a function in runtime.
     *
     * @param name the function name
     * @param func the function to register
     * @throws IllegalArgumentException if the function is unknown or already registered.
     * @since 3.8 beta6
     */
    public static void registerFunction(String name, Function func) {
        FunctionEval.registerFunction(name, func);
    }

    /**
     * Register a function in runtime, or replace the implementation of one.
     *
     * @param name the function name
     * @param func the function to register
     * @param force force registration even if the function is already registered or POI implements it
     * @throws IllegalArgumentException if the function is unknown, cannot be replaced, or is already registered
     *      (and {@code force} is not true).
     * @see FunctionEval#registerFunction(String, Function, boolean)
     * @since 6.1.0
     */
    public static void registerFunction(String name, Function func, boolean force) {
        FunctionEval.registerFunction(name, func, force);
    }

    public void setDebugEvaluationOutputForNextEval(boolean value) {
        dbgEvaluationOutputForNextEval = value;
    }

    public boolean isDebugEvaluationOutputForNextEval() {
        return dbgEvaluationOutputForNextEval;
    }
}
