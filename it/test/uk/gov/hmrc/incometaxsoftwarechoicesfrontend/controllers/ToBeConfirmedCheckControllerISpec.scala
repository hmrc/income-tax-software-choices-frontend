/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.incometaxsoftwarechoicesfrontend.controllers

import org.jsoup.Jsoup
import org.scalatest.BeforeAndAfterEach
import play.api.http.Status.OK
import play.api.test.Helpers.{await, defaultAwaitTimeout}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.helpers.IntegrationTestConstants.SessionId
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.helpers.{ComponentSpecBase, DatabaseHelper}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.JourneyType.Check
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.SoftwareType.Recognised
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.UserType.{Agent as AgentUserType, SoleTraderOrLandlord}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.VendorFilter.*
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.{SoftwareProduct, UserAnswers, UserType, VendorFilter}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.pages.{EnterSoftwareNamePage, HowYouFindSoftwarePage, UserTypePage}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.views.PageContentBase

import scala.jdk.CollectionConverters.*

class ToBeConfirmedCheckControllerISpec extends ComponentSpecBase with BeforeAndAfterEach with DatabaseHelper {

  private val product = SoftwareProduct(109, "vendor 09", Recognised)

  override def beforeEach(): Unit = {
    super.beforeEach()
    await(userFiltersRepository.collection.drop().toFuture())
  }

  private val newTbcIncomeTypes: Seq[VendorFilter] = Seq(TrustsOrEstates, AveragingRelief, ResidenceAndFIGRegime)
  private val userTypes: Seq[(UserType, String)] =
    Seq(SoleTraderOrLandlord -> "individual", AgentUserType -> "agent")

  s"GET ${routes.ToBeConfirmedCheckController.show().url}" should {
    "display the page correctly for each new unconfirmed income type for individuals and agents" in {
      userTypes.foreach { case (userType, userTypeString) =>
        newTbcIncomeTypes.foreach { incomeType =>
          setupTbcAnswers(Seq(incomeType), userType)

          val response = SoftwareChoicesFrontend.getToBeConfirmedCheck
          val document = Jsoup.parse(response.body)
          val income = ToBeConfirmedCheckViewContent.income(incomeType)

          withClue(s"user type $userTypeString, income type $incomeType: ") {
            response should have(httpStatus(OK))
            document.title() shouldBe ToBeConfirmedCheckViewContent.titleSingle(product.name, income)
            document.mainContent.selectHead("h1").text() shouldBe ToBeConfirmedCheckViewContent.headingSingle(product.name, income)
            document.mainContent.selectNth("p", 1).text() shouldBe ToBeConfirmedCheckViewContent.paragraphOneSingle(income)
            document.mainContent.selectNth("p", 2).text() shouldBe ToBeConfirmedCheckViewContent.paragraphTwoSingle(income)
            document.mainContent.selectNth("p", 3).text() shouldBe ToBeConfirmedCheckViewContent.paragraphThreeSingle(income)
            document.mainContent.selectHead("h2").text() shouldBe ToBeConfirmedCheckViewContent.beforeYouContinueHeading
            document.selectHead(".govuk-back-link").attr("href") shouldBe routes.CheckYourAnswersController.show().url
            assertGettingStartedSection(document, userTypeString)
          }
        }
      }
    }

    "display the page correctly for multiple unconfirmed income types for individuals and agents" in {
      userTypes.foreach { case (userType, userTypeString) =>
        setupTbcAnswers(Seq(AveragingRelief, ResidenceAndFIGRegime), userType)

        val response = SoftwareChoicesFrontend.getToBeConfirmedCheck
        val document = Jsoup.parse(response.body)
        val expectedIncomes = Seq(
          ToBeConfirmedCheckViewContent.averagingRelief,
          ToBeConfirmedCheckViewContent.residenceAndFigRegime
        )

        withClue(s"user type $userTypeString: ") {
          response should have(httpStatus(OK))
          document.title() shouldBe ToBeConfirmedCheckViewContent.titleMultiple(product.name)
          document.mainContent.selectHead("h1").text() shouldBe ToBeConfirmedCheckViewContent.headingMultiple(product.name)
          document.mainContent.selectNth("p", 1).text() shouldBe ToBeConfirmedCheckViewContent.paragraphOneMultiple
          document.mainContent.select("ul.govuk-list--bullet").first().select("li").eachText().asScala.toSeq shouldBe expectedIncomes
          document.mainContent.selectNth("p", 2).text() shouldBe ToBeConfirmedCheckViewContent.paragraphTwoMultiple
          document.mainContent.selectNth("p", 3).text() shouldBe ToBeConfirmedCheckViewContent.paragraphThreeMultiple
          document.mainContent.selectHead("h2").text() shouldBe ToBeConfirmedCheckViewContent.beforeYouContinueHeading
          assertGettingStartedSection(document, userTypeString)
        }
      }
    }
  }

  private object ToBeConfirmedCheckViewContent {
    val trustsOrEstates = "trusts or estates income"
    val averagingRelief = "averaging relief"
    val residenceAndFigRegime = "residence and foreign income and gains (FIG) regime"
    val beforeYouContinueHeading = "Before you continue"
    val gettingStartedHeading = "Getting started with this software"
    val gettingStartedIntro = "If you have not already done so, you must:"
    val authoriseLinkText = "authorise this software for HMRC (opens in new tab)"
    val authoriseLinkUrl = "https://www.gov.uk/guidance/use-making-tax-digital-for-income-tax/get-your-software-ready"
    private val incomeLabels: Map[VendorFilter, String] = Map(
      TrustsOrEstates -> trustsOrEstates,
      AveragingRelief -> averagingRelief,
      ResidenceAndFIGRegime -> residenceAndFigRegime
    )

    def income(incomeType: VendorFilter): String = incomeLabels(incomeType)

    def titleSingle(productName: String, income: String): String =
      s"${headingSingle(productName, income)} - ${PageContentBase.title} - GOV.UK"

    def headingSingle(productName: String, income: String): String =
      s"We cannot confirm $productName will report $income"

    def titleMultiple(productName: String): String =
      s"${headingMultiple(productName)} - ${PageContentBase.title} - GOV.UK"

    def headingMultiple(productName: String): String =
      s"We cannot confirm $productName will report all the required income"

    def paragraphOneSingle(income: String): String =
      s"This software currently supports most of your income, but it cannot report $income."

    def paragraphTwoSingle(income: String): String =
      s"No other Making Tax Digital for Income Tax software can report $income yet."

    def paragraphThreeSingle(income: String): String =
      s"Contact this software provider and check if they plan to add $income. If you do not do this, you might need to change this software later."

    val paragraphOneMultiple =
      "This software currently supports most of your income, but it cannot report:"

    val paragraphTwoMultiple =
      "No other Making Tax Digital for Income Tax software can report these income types or items yet."

    val paragraphThreeMultiple =
      "Contact this software provider and check if they plan to add all the income and items you need. If you do not do this, you might need to change this software later."

    def productWebsiteLinkText(productName: String): String =
      s"Learn more about this software on the $productName website (opens in new tab)"

    val productWebsiteLinkUrl = "09-agent-only.com"

    def signUpLinkText(userType: String): String =
      if (userType == "agent") "sign up your client for Making Tax Digital for Income Tax (opens in new tab)"
      else "sign up for Making Tax Digital for Income Tax (opens in new tab)"

    def signUpLinkUrl(userType: String): String =
      if (userType == "agent") "https://www.gov.uk/guidance/sign-up-your-client-for-making-tax-digital-for-income-tax"
      else "https://www.gov.uk/guidance/sign-up-for-making-tax-digital-for-income-tax"
  }

  private def setupTbcAnswers(tbcIncomes: Seq[VendorFilter], userType: UserType): Unit = {
    val userAnswers = UserAnswers()
      .set(HowYouFindSoftwarePage, Check).get
      .set(EnterSoftwareNamePage, product).get
      .set(UserTypePage, userType).get

    setupAnswers(SessionId, Some(userAnswers), Seq[VendorFilter](VendorFilter.Agent, SoleTrader) ++ tbcIncomes)
  }

  private def assertGettingStartedSection(document: org.jsoup.nodes.Document, userType: String): Unit = {
    import ToBeConfirmedCheckViewContent.*

    val section = document.selectHead(".getting-started-section")
    val signUpUrl = signUpLinkUrl(userType)

    section.selectHead("h2").text() shouldBe gettingStartedHeading
    section.selectHead(".app-getting-started-box > p").text() shouldBe gettingStartedIntro
    section.select("ul.govuk-list--bullet li").eachText().asScala.toSeq shouldBe Seq(
      signUpLinkText(userType),
      authoriseLinkText
    )
    section.selectHead(s"a[href='$productWebsiteLinkUrl']").text() shouldBe productWebsiteLinkText(product.name)
    section.selectHead(s"a[href='$signUpUrl']").text() shouldBe signUpLinkText(userType)
    section.selectHead(s"a[href='$authoriseLinkUrl']").text() shouldBe authoriseLinkText
  }
}
