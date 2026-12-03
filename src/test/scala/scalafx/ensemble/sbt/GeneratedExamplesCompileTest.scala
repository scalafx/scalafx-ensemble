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
import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Path}
import java.util.Comparator

/**
 * Compiles code generated for every example, the same code a user gets when saving an example as an SBT project,
 * using the Scala 3 compiler. Only dependencies of a generated project are on the compilation classpath:
 * Scala library, ScalaFX, and JavaFX.
 *
 * Scala 3 only, generated projects use Scala 3.
 */
class GeneratedExamplesCompileTest extends AnyFlatSpec with should.Matchers with BeforeAndAfterAll {

  private lazy val tempDir: Path = Files.createTempDirectory("scalafx-ensemble-compile-test")

  override def afterAll(): Unit = {
    if (Files.exists(tempDir)) {
      val paths = Files.walk(tempDir)
      try paths.sorted(Comparator.reverseOrder[Path]()).forEach(p => Files.delete(p))
      finally paths.close()
    }
    super.afterAll()
  }

  /** Template `build.sbt` for projects saved by Ensemble. */
  private lazy val buildSbtTemplate: String = {
    val is = classOf[ExampleInfo].getResourceAsStream("/scalafx/ensemble/sbt/build.sbt")
    require(is != null, "Cannot find sample project template build.sbt")
    try new String(is.readAllBytes(), StandardCharsets.UTF_8)
    finally is.close()
  }

  private def templateValue(regex: scala.util.matching.Regex): String =
    regex
      .findFirstMatchIn(buildSbtTemplate)
      .map(_.group(1))
      .getOrElse(fail(s"Cannot find `$regex` in the sample project template build.sbt"))

  /** Test dependency classpath, passed from the build. */
  private lazy val testClasspath: Seq[File] =
    Option(System.getProperty("scalafx.ensemble.test.classpath"))
      .getOrElse(fail("System property `scalafx.ensemble.test.classpath` is not set, it should be set in build.sbt"))
      .split(File.pathSeparator)
      .toSeq
      .filter(_.nonEmpty)
      .map(new File(_))

  /**
   * ScalaFX version of a jar, if it is the ScalaFX jar.
   * Jars from Maven repositories include version in the name, `scalafx_3-<version>.jar`.
   * Jars published locally, to Ivy repository, do not, the path is `scalafx_3/<version>/jars/scalafx_3.jar`.
   */
  private def scalafxVersion(jar: File): Option[String] = jar.getName match {
    case s"scalafx_3-$version.jar" => Some(version)
    case "scalafx_3.jar"           => Option(jar.getParentFile).flatMap(d => Option(d.getParentFile)).map(_.getName)
    case _                         => None
  }

  /** Dependencies of a generated project: Scala library, ScalaFX, and JavaFX. */
  private lazy val generatedProjectClasspath: Seq[File] =
    testClasspath.filter { f =>
      val name = f.getName
      name.startsWith("scala-library-") ||
      name.startsWith("scala3-library_3-") ||
      scalafxVersion(f).nonEmpty ||
      name.startsWith("javafx-")
    }

  "Sample project template" should "use the Scala version used for compiling generated code" in {
    val templateVersion = templateValue("""scalaVersion\s*:=\s*"([^"]+)"""".r)

    templateVersion should be(dotty.tools.dotc.config.Properties.versionNumberString)
  }

  it should "use the ScalaFX version used for compiling generated code" in {
    val templateVersion   = templateValue(""""org\.scalafx"\s*%%\s*"scalafx"\s*%\s*"([^"]+)"""".r)
    val classpathVersions = generatedProjectClasspath.flatMap(scalafxVersion)

    classpathVersions should be(Seq(templateVersion))
  }

  "Code generated for all examples" should "compile with no errors or warnings" in {
    withClue(s"Generated project dependencies, from test classpath ${testClasspath.mkString("\n  ", "\n  ", "\n")}") {
      generatedProjectClasspath.map(_.getName).filter(_.startsWith("javafx-")) should not be empty
    }

    val sourceDir = Files.createDirectories(tempDir.resolve("src"))
    val outDir    = Files.createDirectories(tempDir.resolve("classes"))

    val examples = ExampleSources.examples
    examples should not be empty

    val sourceFiles = for (example <- examples) yield {
      val info = new ExampleInfo(example.name, example.group.capitalize)
      val file = sourceDir.resolve(s"${info.packagePath}/${info.classSimpleName}.scala")
      Files.createDirectories(file.getParent)
      Files.write(file, info.sourceCode.getBytes(StandardCharsets.UTF_8))
      file.toString
    }

    val args = Seq(
      "-classpath",
      generatedProjectClasspath.mkString(File.pathSeparator),
      "-d",
      outDir.toString,
      "-deprecation",
      "-feature",
      "-Werror",
      "-color:never"
    ) ++ sourceFiles

    // Compiler messages are printed to the console
    val reporter = dotty.tools.dotc.Main.process(args.toArray)

    withClue(s"Compiler reported ${reporter.errorCount} error(s), see output above. ") {
      reporter.hasErrors should be(false)
    }
    reporter.hasWarnings should be(false)

    // A main object for each example
    for (example <- examples)
      withClue(s"${example.label}: ") {
        Files.exists(outDir.resolve(s"scalafx/ensemble/example/${example.group}/${example.name}Sample.class")) should
          be(true)
      }
  }
}
