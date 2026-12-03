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

import org.scalatest.flatspec.*
import org.scalatest.matchers.*
import scalafx.ensemble.commons.ScalaSyntax.Kind

class ScalaSyntaxTest extends AnyFlatSpec with should.Matchers {

  /** Text and kind of tokens in each line. */
  private def tokens(source: String): Seq[Seq[(String, Kind)]] = {
    val lines = source.split("\n", -1).toSeq
    ScalaSyntax.tokenize(lines).zip(lines).map { case (ts, line) =>
      ts.map(t => line.substring(t.start, t.end) -> t.kind)
    }
  }

  "ScalaSyntax" should "find keywords, but not identifiers containing them" in {
    tokens("val valid = new Foo with Bar") should
      be(Seq(Seq("val" -> Kind.Keyword, "new" -> Kind.Keyword, "with" -> Kind.Keyword)))
  }

  it should "not highlight keywords in quoted identifiers" in {
    tokens("val `type` = 1") should be(Seq(Seq("val" -> Kind.Keyword, "1" -> Kind.Number)))
  }

  it should "find line comments" in {
    tokens("x = 1 // val is not a keyword here") should be(
      Seq(Seq("1" -> Kind.Number, "// val is not a keyword here" -> Kind.Comment))
    )
  }

  it should "find block comments spanning lines, including nested ones" in {
    tokens("a /* one\n /* two */ val\n */ val") should be(
      Seq(
        Seq("/* one"         -> Kind.Comment),
        Seq(" /* two */ val" -> Kind.Comment),
        Seq(" */"            -> Kind.Comment, "val" -> Kind.Keyword)
      )
    )
  }

  it should "find strings with escapes and interpolators" in {
    tokens("""f("a \" val", s"x=$x") """) should be(
      Seq(Seq(""""a \" val"""" -> Kind.StringLit, """s"x=$x"""" -> Kind.StringLit))
    )
  }

  it should "find multi-line strings" in {
    tokens("val s = \"\"\"one\nval two\"\"\"\" + 1") should be(
      Seq(
        Seq("val"             -> Kind.Keyword, "\"\"\"one" -> Kind.StringLit),
        Seq("val two\"\"\"\"" -> Kind.StringLit, "1"       -> Kind.Number)
      )
    )
  }

  it should "find character literals" in {
    tokens("""'a' '\n' 'A'""") should be(
      Seq(Seq("'a'" -> Kind.CharLit, """'\n'""" -> Kind.CharLit, """'A'""" -> Kind.CharLit))
    )
  }

  it should "find numbers" in {
    tokens("0xFF 1_000L 3.14 1e10 2.5f 1.toString") should be(
      Seq(
        Seq(
          "0xFF"   -> Kind.Number,
          "1_000L" -> Kind.Number,
          "3.14"   -> Kind.Number,
          "1e10"   -> Kind.Number,
          "2.5f"   -> Kind.Number,
          "1"      -> Kind.Number
        )
      )
    )
  }

  it should "find annotations" in {
    tokens("@scala.annotation.tailrec def f") should be(
      Seq(Seq("@scala.annotation.tailrec" -> Kind.Annotation, "def" -> Kind.Keyword))
    )
  }

  it should "produce ordered, non-overlapping tokens for every example" in {
    for (example <- ExampleSources.examples) {
      val lines = ExampleSources.load(example.file).split("\n", -1).toSeq
      val all   = ScalaSyntax.tokenize(lines)
      all.size should be(lines.size)
      for ((ts, line) <- all.zip(lines)) {
        var pos = 0
        for (t <- ts) {
          withClue(s"${example.label}: $line") {
            t.start should be >= pos
            t.end should be > t.start
            t.end should be <= line.length
          }
          pos = t.end
        }
      }
      // License header is a comment, followed by package keyword
      all.head.map(_.kind) should be(Seq(Kind.Comment))
    }
  }
}
