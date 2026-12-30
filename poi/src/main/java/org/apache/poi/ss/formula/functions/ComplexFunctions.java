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

package org.apache.poi.ss.formula.functions;

import static org.apache.poi.ss.formula.functions.EngineeringArgs.check;
import static org.apache.poi.ss.formula.functions.EngineeringArgs.function;
import static org.apache.poi.ss.formula.functions.EngineeringArgs.numberFunction;

import java.util.function.BinaryOperator;
import java.util.function.ToDoubleFunction;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

import org.apache.poi.ss.formula.FormulaEvaluationLimits;
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.BoolEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.util.ExcelArithmetic;
import org.apache.poi.ss.util.NumberToTextConverter;

/**
 * Functions of complex numbers, which are text such as "3+4i".
 *
 * @since 6.1.0
 */
public final class ComplexFunctions {

    /**
     * @param suffix 'i' or 'j', or 0 if the number did not have one
     */
    private record ComplexNumber(double re, double im, char suffix) {

        private static final Pattern NUMBER =
                Pattern.compile("[+-]?(?:[0-9]++(?:\\.[0-9]*+)?|\\.[0-9]++)(?:[eE][+-]?[0-9]++)?");

        static ComplexNumber of(double re, double im) {
            return new ComplexNumber(re, im, (char) 0);
        }

        static ComplexNumber polar(double r, double theta) {
            return of(r * Math.cos(theta), r * Math.sin(theta));
        }

        static ComplexNumber from(ValueEval value) throws EvaluationException {
            if (value instanceof BoolEval) {
                throw EvaluationException.invalidValue();
            }
            if (value instanceof NumberEval number) {
                return of(number.getNumberValue(), 0);
            }
            if (value == BlankEval.instance || value == MissingArgEval.instance) {
                return of(0, 0);
            }
            if (value instanceof StringEval text) {
                return parse(text.getStringValue());
            }
            throw EvaluationException.invalidValue();
        }

        private static ComplexNumber parse(String text) throws EvaluationException {
            check(FormulaEvaluationLimits.isNumberTextLengthAllowed(text));
            int length = text.length();
            char suffix = length == 0 ? 0 : text.charAt(length - 1);
            if (suffix != 'i' && suffix != 'j') {
                return of(parseNumber(text), 0);
            }
            // the sign of the imaginary part, which is not that of an exponent
            int sign = length - 2;
            while (sign > 0 && !(isSign(text.charAt(sign)) && "eE".indexOf(text.charAt(sign - 1)) < 0)) {
                sign--;
            }
            String re = text.substring(0, Math.max(sign, 0));
            String im = text.substring(Math.max(sign, 0), length - 1);
            if (im.isEmpty() || im.length() == 1 && isSign(im.charAt(0))) {
                im += "1";
            }
            return new ComplexNumber(re.isEmpty() ? 0 : parseNumber(re), parseNumber(im), suffix);
        }

        private static double parseNumber(String text) throws EvaluationException {
            check(NUMBER.matcher(text).matches());
            Double number = ExcelArithmetic.parseNumber(text);
            check(number != null);
            return number;
        }

        private static double square(double value) {
            return value * value;
        }

        private static boolean isSign(char c) {
            return c == '+' || c == '-';
        }

        ComplexNumber withSuffix(char newSuffix) {
            return new ComplexNumber(re, im, newSuffix);
        }

        double abs() {
            return Math.hypot(re, im);
        }

        double argument() {
            return Math.atan2(im, re);
        }

        ComplexNumber plus(ComplexNumber other) {
            return of(re + other.re, im + other.im);
        }

        ComplexNumber minus(ComplexNumber other) {
            return of(re - other.re, im - other.im);
        }

        ComplexNumber times(ComplexNumber other) {
            return of(re * other.re - im * other.im, re * other.im + im * other.re);
        }

        ComplexNumber times(double factor) {
            return of(re * factor, im * factor);
        }

        ComplexNumber dividedBy(ComplexNumber other) {
            double square = other.re * other.re + other.im * other.im;
            return of((re * other.re + im * other.im) / square, (im * other.re - re * other.im) / square);
        }

        ComplexNumber ln() {
            return of(Math.log(abs()), argument());
        }

        ComplexNumber sin() {
            return of(Math.sin(re) * Math.cosh(im), Math.cos(re) * Math.sinh(im));
        }

        ComplexNumber cos() {
            return of(Math.cos(re) * Math.cosh(im), -Math.sin(re) * Math.sinh(im));
        }

        ComplexNumber tan() {
            double divisor = 2 * (square(Math.cos(re)) + square(Math.sinh(im)));
            return of(Math.sin(2 * re) / divisor, Math.sinh(2 * im) / divisor);
        }

        ComplexNumber sinh() {
            return of(Math.sinh(re) * Math.cos(im), Math.cosh(re) * Math.sin(im));
        }

        ComplexNumber cosh() {
            return of(Math.cosh(re) * Math.cos(im), Math.sinh(re) * Math.sin(im));
        }

        ComplexNumber power(double exponent) {
            return polar(Math.pow(abs(), exponent), argument() * exponent);
        }

        ValueEval toEval() throws EvaluationException {
            NumericFunction.checkValue(re);
            NumericFunction.checkValue(im);
            StringBuilder text = new StringBuilder();
            if (re != 0 || im == 0) {
                text.append(NumberToTextConverter.toText(re == 0 ? 0 : re));
            }
            if (im != 0) {
                if (im > 0 && text.length() > 0) {
                    text.append('+');
                }
                if (im == -1) {
                    text.append('-');
                } else if (im != 1) {
                    text.append(NumberToTextConverter.toText(im));
                }
                text.append(suffix == 0 ? 'i' : suffix);
            }
            return new StringEval(text.toString());
        }
    }

    /** @return the real part of the complex number in an argument, as IMREAL has it */
    static ValueEval real(ValueEval arg, int srcRowIndex, int srcColumnIndex) {
        return part(arg, srcRowIndex, srcColumnIndex, ComplexNumber::re);
    }

    /** @return the imaginary part of the complex number in an argument, as IMAGINARY has it */
    static ValueEval imaginary(ValueEval arg, int srcRowIndex, int srcColumnIndex) {
        return part(arg, srcRowIndex, srcColumnIndex, ComplexNumber::im);
    }

    private static ValueEval part(ValueEval arg, int srcRowIndex, int srcColumnIndex,
                                  ToDoubleFunction<ComplexNumber> part) {
        try {
            ComplexNumber z = ComplexNumber.from(OperandResolver.getSingleValue(arg, srcRowIndex, srcColumnIndex));
            // not -0
            return new NumberEval(part.applyAsDouble(z) + 0.0);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    private static final ComplexNumber ONE = ComplexNumber.of(1, 0);

    public static final FreeRefFunction IMABS = numberFunction(1, 1, args -> complex(args, 0).abs());

    public static final FreeRefFunction IMARGUMENT = numberFunction(1, 1, args -> {
        ComplexNumber z = complex(args, 0);
        check(z.re != 0 || z.im != 0, ErrorEval.DIV_ZERO);
        return z.argument();
    });

    public static final FreeRefFunction IMCONJUGATE = unary(z -> ComplexNumber.of(z.re, -z.im));
    public static final FreeRefFunction IMCOS = unary(ComplexNumber::cos);
    public static final FreeRefFunction IMCOSH = unary(ComplexNumber::cosh);
    public static final FreeRefFunction IMCOT = unary(z -> ONE.dividedBy(z.tan()));
    public static final FreeRefFunction IMCSC = unary(z -> ONE.dividedBy(z.sin()));
    public static final FreeRefFunction IMCSCH = unary(z -> ONE.dividedBy(z.sinh()));
    public static final FreeRefFunction IMDIV = binary(ComplexNumber::dividedBy);
    public static final FreeRefFunction IMEXP = unary(z -> ComplexNumber.polar(Math.exp(z.re), z.im));
    public static final FreeRefFunction IMLN = unary(ComplexNumber::ln);
    public static final FreeRefFunction IMLOG10 = unary(z -> z.ln().times(1 / Math.log(10)));
    public static final FreeRefFunction IMLOG2 = unary(z -> z.ln().times(1 / Math.log(2)));

    public static final FreeRefFunction IMPOWER = function(2, 2, args -> {
        ComplexNumber z = complex(args, 0);
        double exponent = args.strictNumber(1);
        check(z.re != 0 || z.im != 0 || exponent > 0);
        return z.power(exponent).withSuffix(z.suffix).toEval();
    });

    public static final FreeRefFunction IMPRODUCT = aggregate(ComplexNumber::times);
    public static final FreeRefFunction IMSEC = unary(z -> ONE.dividedBy(z.cos()));
    public static final FreeRefFunction IMSECH = unary(z -> ONE.dividedBy(z.cosh()));
    public static final FreeRefFunction IMSIN = unary(ComplexNumber::sin);
    public static final FreeRefFunction IMSINH = unary(ComplexNumber::sinh);
    public static final FreeRefFunction IMSQRT = unary(z -> z.power(0.5));
    public static final FreeRefFunction IMSUB = binary(ComplexNumber::minus);
    public static final FreeRefFunction IMSUM = aggregate(ComplexNumber::plus);
    public static final FreeRefFunction IMTAN = unary(ComplexNumber::tan);

    private ComplexFunctions() {
        // no instances of this class
    }

    private static ComplexNumber complex(EngineeringArgs args, int index) throws EvaluationException {
        return ComplexNumber.from(args.value(index));
    }

    private static FreeRefFunction unary(UnaryOperator<ComplexNumber> operator) {
        return function(1, 1, args -> {
            ComplexNumber z = complex(args, 0);
            return operator.apply(z).withSuffix(z.suffix).toEval();
        });
    }

    private static FreeRefFunction binary(BinaryOperator<ComplexNumber> operator) {
        return function(2, 2, args -> apply(operator, complex(args, 0), complex(args, 1)).toEval());
    }

    private static FreeRefFunction aggregate(BinaryOperator<ComplexNumber> operator) {
        return function(1, 255, args -> {
            ComplexNumber[] result = new ComplexNumber[1];
            for (int i = 0; i < args.count(); i++) {
                args.forEach(i, value -> {
                    ComplexNumber z = ComplexNumber.from(value);
                    result[0] = result[0] == null ? z : apply(operator, result[0], z);
                });
            }
            return (result[0] == null ? ComplexNumber.of(0, 0) : result[0]).toEval();
        });
    }

    /** numbers with "i" and with "j" cannot be used together */
    private static ComplexNumber apply(BinaryOperator<ComplexNumber> operator, ComplexNumber a, ComplexNumber b)
            throws EvaluationException {
        check(a.suffix == 0 || b.suffix == 0 || a.suffix == b.suffix, ErrorEval.VALUE_INVALID);
        return operator.apply(a, b).withSuffix(a.suffix == 0 ? b.suffix : a.suffix);
    }
}
