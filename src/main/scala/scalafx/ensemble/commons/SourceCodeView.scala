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

import scalafx.ensemble.commons.ScalaSyntax.{Kind, Token}
import scalafx.incubator.scene.control.richtext.model.{CodeTextModel, RichParagraph, StyleAttributeMap}
import scalafx.incubator.scene.control.richtext.{CodeArea, SyntaxDecorator}
import scalafx.scene.paint.Color
import scalafx.scene.text.Font

/**
 * Read-only view of Scala source code with syntax highlighting.
 *
 * Uses `CodeArea` from the JavaFX incubator module `jfx.incubator.richtext`,
 * through its ScalaFX wrapper from `scalafx-incubator`.
 */
object SourceCodeView {

  def create(sourceCode: String): CodeArea = new CodeArea {
    syntaxDecorator = ScalaSyntaxDecorator()
    text = sourceCode
    editable = false
    lineNumbersEnabled = true
    font = Font("Monospaced", 12)
  }
}

/** Highlights Scala syntax in a `CodeArea`. */
object ScalaSyntaxDecorator {

  /** Creates a new decorator, each `CodeArea` needs its own, since it caches tokens of the text. */
  def apply(): SyntaxDecorator = {
    // Tokens for all lines, computed when first needed after the text changed
    var tokens: IndexedSeq[Seq[Token]] = IndexedSeq.empty
    var valid                          = false

    def createParagraph(model: CodeTextModel, index: Int): RichParagraph = {
      if (!valid || tokens.size != model.size) {
        tokens = ScalaSyntax.tokenize((0 until model.size).map(model.plainText))
        valid = true
      }

      val text    = model.plainText(index)
      val builder = RichParagraph.builder()
      var pos     = 0
      for (token <- tokens(index)) {
        if (token.start > pos) builder.addSegment(text.substring(pos, token.start))
        builder.addSegment(text.substring(token.start, token.end), style(token.kind))
        pos = token.end
      }
      if (pos < text.length || builder.segmentCount == 0) builder.addSegment(text.substring(pos))
      builder.build()
    }

    SyntaxDecorator(createParagraph, onChange = _ => valid = false)
  }

  private def textColor(color: String, italic: Boolean = false): StyleAttributeMap =
    StyleAttributeMap.builder().setTextColor(Color.web(color)).setItalic(italic).build()

  // Colors of the IntelliJ Light editor color scheme
  private val commentStyle    = textColor("#8C8C8C", italic = true)
  private val stringStyle     = textColor("#067D17")
  private val numberStyle     = textColor("#1750EB")
  private val annotationStyle = textColor("#9E880D")
  private val keywordStyle    = textColor("#0033B3")

  def style(kind: Kind): StyleAttributeMap = kind match {
    case Kind.Comment                  => commentStyle
    case Kind.StringLit | Kind.CharLit => stringStyle
    case Kind.Number                   => numberStyle
    case Kind.Keyword                  => keywordStyle
    case Kind.Annotation               => annotationStyle
  }
}
