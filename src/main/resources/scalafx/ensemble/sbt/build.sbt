name := "@name@"

version := "0.1.0"

scalaVersion := "3.10.1"

libraryDependencies += "org.scalafx" %% "scalafx" % "27.0.0-R40-SNAPSHOT"

Compile / mainClass := Some("@mainClass@")

// Run in separate VM, so there are no issues with double initialization of JavaFX
fork := true

Test / fork := true
