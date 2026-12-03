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

import javafx.scene.text as jfxst
import scalafx.ensemble.commons.ScalaSyntax.{Kind, Token}
import scalafx.incubator.scene.control.richtext.model.{CodeTextModel, RichParagraph, StyleAttributeMap}
import scalafx.incubator.scene.control.richtext.{CodeArea, SyntaxDecorator}
import scalafx.scene.paint.Color
import scalafx.scene.text.Font

import scala.util.Using
import scala.util.control.NonFatal

/**
 * Read-only view of Scala source code with syntax highlighting.
 *
 * Uses `CodeArea` from the JavaFX incubator module `jfx.incubator.richtext`,
 * through its ScalaFX wrapper from `scalafx-incubator`.
 */
object SourceCodeView {

  private[commons] val fontSize = 12

  /**
    * Font family for the code: JetBrains Mono, bundled with the application, see `fonts/OFL.txt` for its license.
    * Regular and italic variants are loaded once, italic is used for comments.
    * Falls back to the logical `Monospaced` font if the bundled font cannot be loaded.
    */
  private[commons] lazy val fontFamily: String = {
    val fontsDir = "/scalafx/ensemble/fonts/"

    // JavaFX API is used, since it returns `null` when font cannot be loaded
    def load(fileName: String): Option[jfxst.Font] =
      try Using.resource(IOUtils.openResource(this, fontsDir + fileName))(in => Option(jfxst.Font.loadFont(in, fontSize)))
      catch {
        case NonFatal(t) =>
          System.err.println(s"Failed to load font $fileName: $t")
          None
      }

    val regular = load("JetBrainsMono-Regular.ttf")
    load("JetBrainsMono-Italic.ttf")
    regular.map(_.getFamily).getOrElse("Monospaced")
  }

  def create(sourceCode: String): CodeArea = new CodeArea {
    syntaxDecorator = ScalaSyntaxDecorator()
    text = sourceCode
    editable = false
    lineNumbersEnabled = true
    font = Font(fontFamily, fontSize)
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

  private def textColor(color: String): StyleAttributeMap =
    StyleAttributeMap.builder().setTextColor(Color.web(color)).build()

  // Colors of the IntelliJ Light editor color scheme
  // Font style alone resolves to the default `System` font, so the font family and size have to be set too
  private val commentStyle = StyleAttributeMap
    .builder()
    .setTextColor(Color.web("#8C8C8C"))
    .setItalic(true)
    .setFontFamily(SourceCodeView.fontFamily)
    .setFontSize(SourceCodeView.fontSize)
    .build()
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
