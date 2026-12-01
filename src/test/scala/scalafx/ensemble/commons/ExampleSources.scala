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

import java.io.File
import scala.io.Source

/** Test helpers for locating and loading example source files. */
object ExampleSources {

  /** One example source file: its group directory (e.g. `layout`) and name without `Ensemble` prefix (e.g. `FlowPane`). */
  case class Example(group: String, name: String, file: File) {
    def label: String = s"$group/$name"
  }

  val exampleBaseDir = new File("src/main/scala/scalafx/ensemble/example")

  /** All examples, sorted by group and name. */
  lazy val examples: Seq[Example] = {
    val dirs = Option(exampleBaseDir.listFiles(f => f.isDirectory)).getOrElse(Array.empty[File]).toSeq
    for {
      dir  <- dirs.sortBy(_.getName)
      file <-
        dir.listFiles(f => f.getName.startsWith("Ensemble") && f.getName.endsWith(".scala")).toSeq.sortBy(_.getName)
    } yield Example(dir.getName, file.getName.stripPrefix("Ensemble").stripSuffix(".scala"), file)
  }

  def load(example: String): String = load(new File(exampleBaseDir, example))

  def load(file: File): String = {
    val bs = Source.fromFile(file)
    try bs.mkString
    finally bs.close()
  }

  /** Difference between the number of opening and closing braces. */
  def braceBalance(source: String): Int = source.count(_ == '{') - source.count(_ == '}')
}
