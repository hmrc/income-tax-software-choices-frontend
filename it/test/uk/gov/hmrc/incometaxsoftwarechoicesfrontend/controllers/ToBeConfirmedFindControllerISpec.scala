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
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.JourneyType.Find
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.UserType.{Agent as AgentUserType, SoleTraderOrLandlord}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.VendorFilter.*
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.{UserAnswers, UserType, VendorFilter}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.pages.{HowYouFindSoftwarePage, UserTypePage}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.views.PageContentBase

import scala.jdk.CollectionConverters.*

class ToBeConfirmedFindControllerISpec extends ComponentSpecBase with BeforeAndAfterEach with DatabaseHelper {

  override def beforeEach(): Unit = {
    super.beforeEach()
    await(userFiltersRepository.collection.drop().toFuture())
  }

  private val newTbcIncomeTypes: Seq[VendorFilter] = Seq(TrustsOrEstates, AveragingRelief, ResidenceAndFIGRegime)
  private val userTypes: Seq[(UserType, String)] =
    Seq(SoleTraderOrLandlord -> "individual", AgentUserType -> "agent")

  s"GET ${routes.ToBeConfirmedFindController.show().url}" should {
    "show guidance for each new unconfirmed income type for individuals and agents" in {
      userTypes.foreach { case (userType, userTypeString) =>
        newTbcIncomeTypes.foreach { incomeType =>
          setupTbcAnswers(Seq(incomeType), userType)

          val response = SoftwareChoicesFrontend.getToBeConfirmedFind
          val document = Jsoup.parse(response.body)
          val title = ToBeConfirmedFindViewContent.title(userTypeString)
          val income = ToBeConfirmedFindViewContent.income(incomeType)

          withClue(s"user type $userTypeString, income type $incomeType: ") {
            response should have(httpStatus(OK))
            document.title() shouldBe ToBeConfirmedFindViewContent.pageTitle(title)
            document.mainContent.selectHead("h1").text() shouldBe title
            document.selectHead(".govuk-back-link").attr("href") shouldBe routes.CheckYourAnswersController.show().url
            document.mainContent.selectNth("p", 1).text() shouldBe ToBeConfirmedFindViewContent.paragraphOneSingle(income)
            document.mainContent.selectNth("p", 2).text() shouldBe ToBeConfirmedFindViewContent.paragraphTwoSingle(income)
            document.mainContent.selectHead("h2").text() shouldBe ToBeConfirmedFindViewContent.subHeading
            document.mainContent.select("ul.govuk-list--bullet").isEmpty shouldBe true
            document.mainContent.select("ol.govuk-list--number li").get(0).text() shouldBe ToBeConfirmedFindViewContent.firstStep(userTypeString)
            document.mainContent.select("ol.govuk-list--number li").get(1).text() shouldBe ToBeConfirmedFindViewContent.secondStepSingle(userTypeString, income)
            document.selectHead("a.govuk-button").attr("href") shouldBe routes.SearchSoftwareController.show().url
            document.selectHead("a.govuk-button").text() shouldBe ToBeConfirmedFindViewContent.continue
          }
        }
      }
    }

    "list multiple unconfirmed income types using the correct wording for individuals and agents" in {
      userTypes.foreach { case (userType, userTypeString) =>
        setupTbcAnswers(Seq(AveragingRelief, ResidenceAndFIGRegime), userType)

        val response = SoftwareChoicesFrontend.getToBeConfirmedFind
        val document = Jsoup.parse(response.body)
        val expectedIncomes = Seq(
          ToBeConfirmedFindViewContent.averagingRelief,
          ToBeConfirmedFindViewContent.residenceAndFigRegime
        )

        withClue(s"user type $userTypeString: ") {
          response should have(httpStatus(OK))
          val title = ToBeConfirmedFindViewContent.title(userTypeString)
          document.title() shouldBe ToBeConfirmedFindViewContent.pageTitle(title)
          document.mainContent.selectHead("h1").text() shouldBe title
          document.selectHead(".govuk-back-link").attr("href") shouldBe routes.CheckYourAnswersController.show().url
          document.mainContent.selectNth("p", 1).text() shouldBe ToBeConfirmedFindViewContent.paragraphOneMultiple
          document.mainContent.select("ul.govuk-list--bullet").first().select("li").eachText().asScala.toSeq shouldBe expectedIncomes
          document.mainContent.selectNth("p", 2).text() shouldBe ToBeConfirmedFindViewContent.paragraphTwoMultiple
          document.mainContent.selectHead("h2").text() shouldBe ToBeConfirmedFindViewContent.subHeading
          document.mainContent.select("ol.govuk-list--number li").get(0).text() shouldBe ToBeConfirmedFindViewContent.firstStep(userTypeString)
          document.mainContent.select("ol.govuk-list--number li").get(1).text() shouldBe ToBeConfirmedFindViewContent.secondStepMultiple(userTypeString)
          document.selectHead("a.govuk-button").attr("href") shouldBe routes.SearchSoftwareController.show().url
          document.selectHead("a.govuk-button").text() shouldBe ToBeConfirmedFindViewContent.continue
        }
      }
    }
  }

  private object ToBeConfirmedFindViewContent {
    private val titleIndividual = "Find software to report the rest of your income"
    private val titleAgent = "Find software to report the rest of your client’s income"
    val subHeading = "What to do now"
    val continue = "Continue"
    private val trustsOrEstates = "trusts or estates income"
    val averagingRelief = "averaging relief"
    val residenceAndFigRegime = "residence and foreign income and gains (FIG) regime"
    private val firstStepIndividual = "Continue to find software that reports the rest of your income."
    private val firstStepAgent = "Continue to find software that reports the rest of your client’s income."
    private val secondStepIndividualMultiple =
      "Contact your preferred software provider and check if they plan to add all your income and items. If you do not do this, you might need to change your software later."
    private val secondStepAgentMultiple =
      "Contact the preferred software provider and check if they plan to add all your client’s income and items. If you do not do this, you or your client might need to change software later."
    private val incomeLabels: Map[VendorFilter, String] = Map(
      TrustsOrEstates -> trustsOrEstates,
      AveragingRelief -> averagingRelief,
      ResidenceAndFIGRegime -> residenceAndFigRegime
    )

    def income(incomeType: VendorFilter): String = incomeLabels(incomeType)

    def title(userType: String): String =
      if (userType == "agent") titleAgent else titleIndividual

    def pageTitle(title: String): String = s"$title - ${PageContentBase.title} - GOV.UK"

    def firstStep(userType: String): String =
      if (userType == "agent") firstStepAgent else firstStepIndividual

    def paragraphOneSingle(income: String): String =
      s"There is currently no Making Tax Digital for Income Tax software that can report $income."

    def paragraphTwoSingle(income: String): String =
      s"More software that reports $income will become available on this tool in future."

    val paragraphOneMultiple =
      "There is currently no Making Tax Digital for Income Tax software that can report:"

    val paragraphTwoMultiple =
      "More software that can report these will become available on this tool in future."

    def secondStepSingle(userType: String, income: String): String =
      if (userType == "agent") {
        s"Contact the preferred software provider and check if they plan to add $income. If you do not do this, you or your client might need to change software later."
      } else {
        s"Contact your preferred software provider and check if they plan to add $income. If you do not do this, you might need to change your software later."
      }

    def secondStepMultiple(userType: String): String =
      if (userType == "agent") secondStepAgentMultiple else secondStepIndividualMultiple
  }

  private def setupTbcAnswers(tbcIncomes: Seq[VendorFilter], userType: UserType): Unit = {
    val userAnswers = UserAnswers()
      .set(HowYouFindSoftwarePage, Find).get
      .set(UserTypePage, userType).get

    setupAnswers(SessionId, Some(userAnswers), Seq[VendorFilter](VendorFilter.Agent, SoleTrader) ++ tbcIncomes)
  }
}
