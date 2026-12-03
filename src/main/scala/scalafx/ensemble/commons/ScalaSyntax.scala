/*
 * Copyright (c) 2012-2026, ScalaFX Project
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *     * Redistributions of source code must retain the above copyright
 *       notice, this list of conditions and the following disclaimer.
 *     * Redistributions in binary form must reproduce the above copyright
 *       notice, this list of conditions and the following disclaimer in the
 *       documentation and/or other materials provided with the distribution.
 *     * Neither the name of the ScalaFX Project nor the
 *       names of its contributors may be used to endorse or promote products
 *       derived from this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE SCALAFX PROJECT OR ITS CONTRIBUTORS BE LIABLE
 * FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
 * DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
 * SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED
 * AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */

package scalafx.ensemble.commons

import java.util.regex.Pattern
import scala.collection.mutable.ArrayBuffer

/**
 * Simple tokenizer used to highlight Scala source code.
 *
 * It recognizes comments, string and character literals, numbers, keywords, and annotations.
 * It is not a full Scala lexer, it is intended for display of the example code.
 */
object ScalaSyntax {

  sealed abstract class Kind
  object Kind {
    case object Comment    extends Kind
    case object StringLit  extends Kind
    case object CharLit    extends Kind
    case object Number     extends Kind
    case object Keyword    extends Kind
    case object Annotation extends Kind
  }

  /** Highlighted part of a line, from `start` (inclusive) to `end` (exclusive). */
  final case class Token(start: Int, end: Int, kind: Kind)

  val keywords: Set[String] = Set(
    "abstract",
    "case",
    "catch",
    "class",
    "def",
    "do",
    "else",
    "enum",
    "export",
    "extends",
    "false",
    "final",
    "finally",
    "for",
    "forSome",
    "given",
    "if",
    "implicit",
    "import",
    "lazy",
    "match",
    "new",
    "null",
    "object",
    "override",
    "package",
    "private",
    "protected",
    "return",
    "sealed",
    "super",
    "then",
    "this",
    "throw",
    "trait",
    "true",
    "try",
    "type",
    "val",
    "var",
    "while",
    "with",
    "yield",
    // Soft keywords that are unlikely to be used as identifiers
    "derives",
    "extension",
    "infix",
    "inline",
    "opaque",
    "transparent",
    "using"
  )

  private val identifierPattern = Pattern.compile("""[A-Za-z_$][A-Za-z0-9_$]*""")
  private val annotationPattern = Pattern.compile("""@[A-Za-z_$][A-Za-z0-9_$.]*""")
  private val numberPattern     =
    Pattern.compile("""0[xX][0-9a-fA-F_]+[lL]?|[0-9][0-9_]*(\.[0-9][0-9_]*)?([eE][+-]?[0-9]+)?[lLfFdD]?""")
  private val charPattern = Pattern.compile("""'(\\u[0-9a-fA-F]{4}|\\.|[^\\'])'""")

  /** State carried from one line to the next. */
  private final case class State(commentDepth: Int, inMultilineString: Boolean)

  /** Tokenize lines of source code, multi-line comments and strings are tracked across lines. */
  def tokenize(lines: Seq[String]): IndexedSeq[Seq[Token]] = {
    var state = State(commentDepth = 0, inMultilineString = false)
    lines.map { line =>
      val (tokens, next) = tokenizeLine(line, state)
      state = next
      tokens
    }.toIndexedSeq
  }

  private def tokenizeLine(line: String, initial: State): (Seq[Token], State) = {
    val tokens = ArrayBuffer.empty[Token]
    val n      = line.length
    var state  = initial
    var i      = 0

    def matchAt(pattern: Pattern, at: Int): Int = {
      val m = pattern.matcher(line).region(at, n)
      if (m.lookingAt()) m.end() else -1
    }

    // Scan block comment from `from`, after its opening, return end position. Comments can be nested.
    def scanComment(from: Int): Int = {
      var j = from
      while (j < n && state.commentDepth > 0) {
        if (line.startsWith("/*", j)) {
          state = state.copy(commentDepth = state.commentDepth + 1)
          j += 2
        } else if (line.startsWith("*/", j)) {
          state = state.copy(commentDepth = state.commentDepth - 1)
          j += 2
        } else j += 1
      }
      j
    }

    // Scan multi-line string from `from`, after the opening quotes, return end position.
    def scanMultilineString(from: Int): Int = {
      val close = line.indexOf("\"\"\"", from)
      if (close < 0) n
      else {
        // Extra quotes before the closing ones are part of the string
        var j = close + 3
        while (j < n && line.charAt(j) == '"') j += 1
        state = state.copy(inMultilineString = false)
        j
      }
    }

    // Scan single-line string from `from`, after the opening quote, return end position.
    def scanString(from: Int): Int = {
      var j = from
      while (j < n && line.charAt(j) != '"') j += (if (line.charAt(j) == '\\') 2 else 1)
      math.min(j + 1, n)
    }

    // Scan string that has opening quotes at `at`, return end position.
    def scanAnyString(at: Int): Int =
      if (line.startsWith("\"\"\"", at)) {
        state = state.copy(inMultilineString = true)
        scanMultilineString(at + 3)
      } else scanString(at + 1)

    // Continue comment or string from previous line
    if (state.commentDepth > 0) {
      i = scanComment(0)
      tokens += Token(0, i, Kind.Comment)
    } else if (state.inMultilineString) {
      i = scanMultilineString(0)
      tokens += Token(0, i, Kind.StringLit)
    }

    while (i < n) {
      val c = line.charAt(i)
      if (line.startsWith("//", i)) {
        tokens += Token(i, n, Kind.Comment)
        i = n
      } else if (line.startsWith("/*", i)) {
        state = state.copy(commentDepth = 1)
        val end = scanComment(i + 2)
        tokens += Token(i, end, Kind.Comment)
        i = end
      } else if (c == '"') {
        val end = scanAnyString(i)
        tokens += Token(i, end, Kind.StringLit)
        i = end
      } else if (c == '\'') {
        val end = matchAt(charPattern, i)
        if (end > 0) {
          tokens += Token(i, end, Kind.CharLit)
          i = end
        } else i += 1
      } else if (c == '`') {
        // Quoted identifier, may contain keywords
        val close = line.indexOf('`', i + 1)
        i = if (close < 0) n else close + 1
      } else if (c == '@') {
        val end = matchAt(annotationPattern, i)
        if (end > 0) {
          tokens += Token(i, end, Kind.Annotation)
          i = end
        } else i += 1
      } else if (Character.isDigit(c)) {
        val end = math.max(matchAt(numberPattern, i), i + 1)
        tokens += Token(i, end, Kind.Number)
        i = end
      } else if (Character.isLetter(c) || c == '_' || c == '$') {
        val end = math.max(matchAt(identifierPattern, i), i + 1)
        if (end < n && line.charAt(end) == '"') {
          // Interpolated string, like `s"..."`
          val stringEnd = scanAnyString(end)
          tokens += Token(i, stringEnd, Kind.StringLit)
          i = stringEnd
        } else {
          if (keywords.contains(line.substring(i, end))) tokens += Token(i, end, Kind.Keyword)
          i = end
        }
      } else i += 1
    }

    (tokens.toSeq, state)
  }
}
