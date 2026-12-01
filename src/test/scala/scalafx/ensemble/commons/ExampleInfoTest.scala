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

class ExampleInfoTest extends AnyFlatSpec with should.Matchers {

  import ExampleSources.*

  "ExampleSources" should "find examples to test" in {
    examples should not be empty
  }

  // ---------------------------------------------------------------------------------------------
  // Name and path helpers
  // ---------------------------------------------------------------------------------------------

  "ExampleInfo.formatAddSpaces" should "insert spaces before capital letters" in {
    ExampleInfo.formatAddSpaces("FlowPane") should be("Flow Pane")
    ExampleInfo.formatAddSpaces("ToolBar") should be("Tool Bar")
    ExampleInfo.formatAddSpaces("Button") should be("Button")
  }

  "ExampleInfo.formatNoSpaces" should "remove spaces" in {
    ExampleInfo.formatNoSpaces("Flow Pane") should be("FlowPane")
    ExampleInfo.formatNoSpaces("FlowPane") should be("FlowPane")
  }

  "ExampleInfo.thumbnailPath" should "point to the sample image in the group directory" in {
    ExampleInfo.thumbnailPath("Flow Pane", "Layout") should be("/scalafx/ensemble/example/layout/FlowPaneSample.png")
  }

  "ExampleInfo.sourcecodePath" should "point to the example source in the group directory" in {
    ExampleInfo.sourcecodePath("Flow Pane", "Layout") should be("/scalafx/ensemble/example/layout/EnsembleFlowPane.scala")
  }

  "ExampleInfo.className" should "return the fully qualified example class name" in {
    ExampleInfo.className("Flow Pane", "Layout") should be("scalafx.ensemble.example.layout.EnsembleFlowPane")
  }

  // ---------------------------------------------------------------------------------------------
  // Metadata extraction
  // ---------------------------------------------------------------------------------------------

  "ExampleInfo.extractStageProperties" should "extract stage properties from comments" in {
    val sourceRaw = load("controls/EnsembleToolBar.scala")

    ExampleInfo.extractStageProperties(sourceRaw) should be(Seq("width = 400", "height = 150"))
  }

  it should "return no properties when there are none" in {
    val sourceRaw = load("controls/EnsembleButton.scala")

    ExampleInfo.extractStageProperties(sourceRaw) should be(empty)
  }

  "ExampleInfo.extractPackageName" should "extract package name" in {
    ExampleInfo.extractPackageName("package a.b.c\n\nobject X") should be("a.b.c")
  }

  it should "return empty string when there is no package" in {
    ExampleInfo.extractPackageName("object X") should be("")
  }

  // ---------------------------------------------------------------------------------------------
  // Source code conversion: specific examples
  // ---------------------------------------------------------------------------------------------

  "ExampleInfo.convertSourceCode" should "add stage properties to the primary stage" in {
    val converted = ExampleInfo.convertSourceCode(load("layout/EnsembleFlowPane.scala"))

    val stageStart = converted.indexOf("stage = new JFXApp3.PrimaryStage {")
    val sceneStart = converted.indexOf("scene = new Scene {")
    stageStart should be >= 0
    sceneStart should be > stageStart

    val stageHeader = converted.substring(stageStart, sceneStart)
    stageHeader should include("width = 400")
    stageHeader should include("height = 500")
    stageHeader should include("resizable = false")

    // Indented the same as other stage properties, like `title`
    stageHeader should include("\n      title = ")
    stageHeader should include("\n      width = 400\n")
  }

  it should "keep the license header of the original source" in {
    val sourceRaw = load("controls/EnsembleButton.scala")
    val header = sourceRaw.substring(0, sourceRaw.indexOf("*/") + 2)

    val converted = ExampleInfo.convertSourceCode(sourceRaw)

    header should include("Copyright (c)")
    header should include("Redistribution and use in source and binary forms")
    converted should startWith(header + "\npackage scalafx.ensemble.example.controls\n")
  }

  it should "use a short copyright notice when the source has no license header" in {
    val sourceRaw =
      """package a.b
        |
        |import scalafx.ensemble.commons.EnsembleExample
        |import scalafx.scene.layout.VBox
        |
        |/** A comment that is not a license header. */
        |class EnsembleFoo extends EnsembleExample {
        |  def getContent: VBox = new VBox {
        |  }
        |}
        |""".stripMargin

    val converted = ExampleInfo.convertSourceCode(sourceRaw)

    converted should startWith(ExampleInfo.defaultLicenseHeader + "\npackage a.b\n")
    converted should include("/** A comment that is not a license header. */")
    converted should include("object FooSample extends JFXApp3 {")
  }

  it should "keep resource annotations, so resources can be copied to the generated project" in {
    val converted = ExampleInfo.convertSourceCode(load("layout/EnsembleFlowPane.scala"))

    converted should include("@resource /scalafx/ensemble/images/icon-48x48.png")
  }

  it should "use Unix line endings" in {
    val converted = ExampleInfo.convertSourceCode(load("controls/EnsembleButton.scala").replace("\r\n", "\n").replace("\n", "\r\n"))

    converted should not include "\r\n"
  }

  // ---------------------------------------------------------------------------------------------
  // Source code conversion: every example
  // ---------------------------------------------------------------------------------------------

  for (example <- examples) {
    it should s"convert ${example.label} to a standalone JFXApp3 application" in {
      val sourceRaw = load(example.file)
      val converted = ExampleInfo.convertSourceCode(sourceRaw)

      // Standalone application object
      converted should include(s"object ${example.name}Sample extends JFXApp3 {")
      converted should include("override def start(): Unit =")
      converted should include("stage = new JFXApp3.PrimaryStage {")
      converted should include(s"""title = "${ExampleInfo.formatAddSpaces(example.name)} Example"""")
      converted should include("scene = new Scene {")
      converted should include("import scalafx.application.JFXApp3")
      converted should include("import scalafx.scene.Scene")

      // Package is preserved
      converted should include(s"package scalafx.ensemble.example.${example.group}\n")

      // No dependencies on Ensemble internals
      converted should not include "EnsembleExample"
      converted should not include "import scalafx.ensemble."
      converted should not include "getContent"
      converted should not include "@stage-property"

      // Many example sources use CRLF line endings, generated code should not
      converted should not include "\r"

      // Two braces are opened for stage and scene, and two are added to close them
      braceBalance(converted) should be(braceBalance(sourceRaw))
    }
  }

  // ---------------------------------------------------------------------------------------------
  // ExampleInfo instance, source loaded from the classpath
  // ---------------------------------------------------------------------------------------------

  "ExampleInfo" should "provide class name and package of the generated sample" in {
    val info = new ExampleInfo("Flow Pane", "Layout")

    info.classSimpleName should be("FlowPaneSample")
    info.packageName should be("scalafx.ensemble.example.layout")
    info.packagePath should be("scalafx/ensemble/example/layout")
  }

  it should "list a resource used by the example" in {
    new ExampleInfo("Flow Pane", "Layout").resources should be(Set("/scalafx/ensemble/images/icon-48x48.png"))
  }

  it should "list multiple resources used by the example" in {
    new ExampleInfo("Image Creation", "Images").resources should be(
      Set("/scalafx/ensemble/images/icon-48x48.png", "/scalafx/ensemble/images/scala-logo.png")
    )
  }

  it should "list no resources when the example does not use any" in {
    new ExampleInfo("Button", "Controls").resources should be(empty)
  }

  for (example <- examples) {
    it should s"load and convert ${example.label} from the classpath" in {
      val info = new ExampleInfo(example.name, example.group.capitalize)

      info.classSimpleName should be(s"${example.name}Sample")
      info.packageName should be(s"scalafx.ensemble.example.${example.group}")
      info.sourceCode should be(ExampleInfo.convertSourceCode(load(example.file)))
      for (resource <- info.resources)
        withClue(s"Resource $resource: ") {
          getClass.getResource(resource) should not be null
        }
    }
  }
}
