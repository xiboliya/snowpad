/**
 * Copyright (C) 2026 冰原
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */

package com.xiboliya.snowpad.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 四则运算算式计算器。支持半角与全角的+ - * /运算符、小数、括号及正负号。
 * 
 * @author 冰原
 * 
 */
public final class ExpressionCalculator {
  private static final int DIVIDE_SCALE = 10; // 除法保留的小数位数
  private static String text; // 规范化后的算式，每次计算时覆盖
  private static int index; // 当前解析位置，每次计算时归零

  private ExpressionCalculator() {
  }

  /**
   * 计算算式的得数
   * 
   * @param expression 算式
   * @return 得数字符串
   * @throws IllegalArgumentException 算式语法错误或除数为0
   */
  public static String calculate(String expression) {
    if (expression == null || expression.trim().length() == 0) {
      throw new IllegalArgumentException("算式为空");
    }
    String clean = expression.trim();
    // 兼容末尾带等号的算式
    if (clean.endsWith("=") || clean.endsWith("＝")) {
      clean = clean.substring(0, clean.length() - 1).trim();
    }
    text = normalize(clean);
    index = 0;
    BigDecimal value = parseExpression();
    skipWhitespace();
    if (!isEnd()) {
      throw new IllegalArgumentException("算式格式错误");
    }
    return format(value);
  }

  /**
   * 将全角运算符、括号、小数点及空格转换为半角，便于统一解析
   * 
   * @param expression 原始算式
   * @return 规范化后的算式
   */
  private static String normalize(String expression) {
    StringBuilder stb = new StringBuilder();
    int length = expression.length();
    for (int i = 0; i < length; i++) {
      char c = expression.charAt(i);
      switch (c) {
        case '＋':
          c = '+';
          break;
        case '－':
          c = '-';
          break;
        case '×':
        case '＊':
          c = '*';
          break;
        case '÷':
        case '／':
          c = '/';
          break;
        case '（':
          c = '(';
          break;
        case '）':
          c = ')';
          break;
        case '．':
          c = '.';
          break;
        case '　':
          c = ' ';
          break;
      }
      stb.append(c);
    }
    return stb.toString();
  }

  /**
   * 格式化得数：去掉末尾多余的0，不使用科学计数法
   * 
   * @param value 计算结果
   * @return 得数字符串
   */
  private static String format(BigDecimal value) {
    if (value.compareTo(BigDecimal.ZERO) == 0) {
      return "0";
    }
    return value.stripTrailingZeros().toPlainString();
  }

  /**
   * 加减法（低优先级）
   * 
   * @return 运算结果
   */
  private static BigDecimal parseExpression() {
    BigDecimal value = parseTerm();
    while (true) {
      skipWhitespace();
      if (isEnd()) {
        break;
      }
      char c = text.charAt(index);
      if (c != '+' && c != '-') {
        break;
      }
      index++;
      BigDecimal right = parseTerm();
      value = (c == '+') ? value.add(right) : value.subtract(right);
    }
    return value;
  }

  /**
   * 乘除法（高优先级）
   * 
   * @return 运算结果
   */
  private static BigDecimal parseTerm() {
    BigDecimal value = parseFactor();
    while (true) {
      skipWhitespace();
      if (isEnd()) {
        break;
      }
      char c = text.charAt(index);
      if (c != '*' && c != '/') {
        break;
      }
      index++;
      BigDecimal right = parseFactor();
      if (c == '*') {
        value = value.multiply(right);
      } else {
        if (right.compareTo(BigDecimal.ZERO) == 0) {
          throw new IllegalArgumentException("除数不能为0");
        }
        value = value.divide(right, DIVIDE_SCALE, RoundingMode.HALF_UP);
      }
    }
    return value;
  }

  /**
   * 数字、括号或正负号
   * 
   * @return 运算结果
   */
  private static BigDecimal parseFactor() {
    skipWhitespace();
    if (isEnd()) {
      throw new IllegalArgumentException("算式不完整");
    }
    char c = text.charAt(index);
    if (c == '+' || c == '-') {
      index++;
      BigDecimal value = parseFactor();
      return (c == '-') ? value.negate() : value;
    }
    if (c == '(') {
      index++;
      BigDecimal value = parseExpression();
      skipWhitespace();
      if (isEnd() || text.charAt(index) != ')') {
        throw new IllegalArgumentException("括号不匹配");
      }
      index++;
      return value;
    }
    int start = index;
    boolean hasDigit = false;
    boolean hasDot = false;
    while (!isEnd()) {
      char d = text.charAt(index);
      if (d >= '0' && d <= '9') {
        hasDigit = true;
        index++;
      } else if (d == '.' && !hasDot) {
        hasDot = true;
        index++;
      } else {
        break;
      }
    }
    if (!hasDigit) {
      throw new IllegalArgumentException("无效的数字");
    }
    try {
      return new BigDecimal(text.substring(start, index));
    } catch (NumberFormatException x) {
      throw new IllegalArgumentException("无效的数字");
    }
  }

  /**
   * 跳过空白字符
   */
  private static void skipWhitespace() {
    while (!isEnd() && Character.isWhitespace(text.charAt(index))) {
      index++;
    }
  }

  /**
   * 是否已解析到算式末尾
   * 
   * @return 到达末尾时返回true
   */
  private static boolean isEnd() {
    return index >= text.length();
  }
}
