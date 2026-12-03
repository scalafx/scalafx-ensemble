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

package scalafx.ensemble.sbt

import org.scalatest.BeforeAndAfterAll
import org.scalatest.flatspec.*
import org.scalatest.matchers.*
import scalafx.ensemble.commons.{ExampleInfo, ExampleSources}

import java.io.File
import java.nio.file.{Files, Path}
import java.util.Comparator

class SBTProjectBuilderTest extends AnyFlatSpec with should.Matchers with BeforeAndAfterAll {

  private lazy val tempDir: Path = Files.createTempDirectory("scalafx-ensemble-sbt-test")

  override def afterAll(): Unit = {
    // Delete temporary directory, children first
    if (Files.exists(tempDir)) {
      val paths = Files.walk(tempDir)
      try paths.sorted(Comparator.reverseOrder[Path]()).forEach(p => Files.delete(p))
      finally paths.close()
    }
    super.afterAll()
  }

  private def read(file: File): String = new String(Files.readAllBytes(file.toPath), "UTF-8")

  private def createProject(projectName: String, exampleName: String, groupName: String): (File, ExampleInfo) = {
    val projectDir = tempDir.resolve(projectName).toFile
    val info       = new ExampleInfo(exampleName, groupName)
    SBTProjectBuilder.createSampleProject(projectDir, info)
    (projectDir, info)
  }

  "SBTProjectBuilder" should "create all project files" in {
    val (projectDir, info) = createProject("flow-pane", "Flow Pane", "Layout")

    new File(projectDir, "build.sbt") should be a Symbol("file")
    new File(projectDir, "project/build.properties") should be a Symbol("file")
    new File(projectDir, "README.md") should be a Symbol("file")
    new File(projectDir, s"src/main/scala/${info.packagePath}/${info.classSimpleName}.scala") should be a Symbol("file")
  }

  it should "write converted sample source code" in {
    val (projectDir, info) = createProject("button", "Button", "Controls")

    val sourceFile = new File(projectDir, "src/main/scala/scalafx/ensemble/example/controls/ButtonSample.scala")
    read(sourceFile) should be(info.sourceCode)
  }

  it should "fill in project name and main class in build.sbt" in {
    val (projectDir, _) = createProject("my-tool-bar", "Tool Bar", "Controls")

    val buildSbt = read(new File(projectDir, "build.sbt"))
    buildSbt should include("""name := "my-tool-bar"""")
    buildSbt should include("""Compile / mainClass := Some("scalafx.ensemble.example.controls.ToolBarSample")""")
    buildSbt should not include "@name@"
    buildSbt should not include "@mainClass@"
  }

  it should "use the directory name, not URI encoded, as project name" in {
    val (projectDir, _) = createProject("My Démo", "Button", "Controls")

    read(new File(projectDir, "build.sbt")) should include("""name := "My Démo"""")
  }

  it should "use project names with `$` literally" in {
    val (projectDir, _) = createProject("my$1demo", "Button", "Controls")

    read(new File(projectDir, "build.sbt")) should include("""name := "my$1demo"""")
  }

  it should "escape quotes and backslashes in project name" in {
    // Not valid file name characters on Windows
    assume(File.separatorChar == '/')

    val (projectDir, _) = createProject("""my "quoted" \ demo""", "Button", "Controls")

    read(new File(projectDir, "build.sbt")) should include("""name := "my \"quoted\" \\ demo"""")
  }

  "SBTProjectBuilder.escapeStringLiteral" should "escape quotes and backslashes" in {
    SBTProjectBuilder.escapeStringLiteral("""a"b\c""") should be("""a\"b\\c""")
    SBTProjectBuilder.escapeStringLiteral("plain $1") should be("plain $1")
  }

  "SBTProjectBuilder" should "use ScalaFX and Scala versions in build.sbt" in {
    val (projectDir, _) = createProject("versions", "Button", "Controls")

    val buildSbt = read(new File(projectDir, "build.sbt"))
    buildSbt should include regex """scalaVersion\s*:=\s*"3\.\d+\.\d+""""
    buildSbt should include regex """"org\.scalafx"\s*%%\s*"scalafx"\s*%\s*"\d+\.\d+\.\d+-R\d+(-SNAPSHOT)?""""
    buildSbt should include("fork := true")
  }

  it should "specify SBT version in project/build.properties" in {
    val (projectDir, _) = createProject("sbt-version", "Button", "Controls")

    read(new File(projectDir, "project/build.properties")) should include regex """(?m)^sbt\.version=\d+\.\d+\.\d+$"""
  }

  it should "copy resources used by the sample" in {
    val (projectDir, info) = createProject("image-creation", "Image Creation", "Images")

    info.resources should not be empty
    for (resource <- info.resources) {
      val copied = new File(projectDir, "src/main/resources" + resource)
      copied should be a Symbol("file")

      val original = getClass.getResourceAsStream(resource)
      try Files.readAllBytes(copied.toPath) should be(original.readAllBytes())
      finally original.close()
    }
  }

  it should "not create resources directory when sample has no resources" in {
    val (projectDir, info) = createProject("no-resources", "Button", "Controls")

    info.resources should be(empty)
    new File(projectDir, "src/main/resources").exists() should be(false)
  }

  it should "overwrite an existing project" in {
    createProject("overwrite", "Button", "Controls")
    val (projectDir, info) = createProject("overwrite", "Button", "Controls")

    read(new File(projectDir, s"src/main/scala/${info.packagePath}/${info.classSimpleName}.scala")) should be(
      info.sourceCode
    )
  }

  for (example <- ExampleSources.examples) {
    it should s"create project for ${example.label}" in {
      val (projectDir, info) =
        createProject(s"${example.group}-${example.name}", example.name, example.group.capitalize)

      new File(projectDir, s"src/main/scala/${info.packagePath}/${info.classSimpleName}.scala") should be a
        Symbol("file")
      for (resource <- info.resources)
        new File(projectDir, "src/main/resources" + resource) should be a Symbol("file")
    }
  }
}
