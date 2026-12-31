import sbt.*

object AppDependencies {

  private val bootstrapPlayVersion = "10.10.0"
  private val playFrontendHMRCVersion = "13.19.0"
  private val hmrcMongoVersion = "2.15.0"
  private val jQueryVersion = "4.1.0"
  private val digitalEngagementPlatformChatVersion = "1.8.0"

  val compile: Seq[ModuleID] = Seq(
    "uk.gov.hmrc" %% "bootstrap-frontend-play-30" % bootstrapPlayVersion,
    "uk.gov.hmrc" %% "play-frontend-hmrc-play-30" % playFrontendHMRCVersion,
    "uk.gov.hmrc.mongo" %% "hmrc-mongo-play-30" % hmrcMongoVersion,
    "org.webjars" % "jquery" % jQueryVersion,
    "uk.gov.hmrc" %% "digital-engagement-platform-chat-30" % digitalEngagementPlatformChatVersion
  )

  private val scalacheckVersion = "3.2.20.0"
  private val jsoupVersion = "1.24.1"

  val test: Seq[ModuleID] = Seq(
    "uk.gov.hmrc" %% "bootstrap-test-play-30" % bootstrapPlayVersion % "test",
    "uk.gov.hmrc.mongo" %% "hmrc-mongo-test-play-30" % hmrcMongoVersion % "test",
    "org.scalatestplus" %% "scalacheck-1-20" % scalacheckVersion % "test",
    "org.jsoup" % "jsoup" % jsoupVersion % "test"
  )

  val itTest: Seq[ModuleID] = Seq()

}
