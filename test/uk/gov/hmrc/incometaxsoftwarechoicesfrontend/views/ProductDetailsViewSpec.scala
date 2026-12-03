/*
 * Copyright 2023 HM Revenue & Customs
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

package uk.gov.hmrc.incometaxsoftwarechoicesfrontend.views

import org.jsoup.Jsoup
import org.jsoup.nodes.{Document, Element}
import org.scalatest.{Assertion, BeforeAndAfterEach}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.config.featureswitch.FeatureSwitch.NewNonMandatedIncomeSources
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.config.featureswitch.FeatureSwitching
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.FeatureStatus.{Available, Intended, ToBeConfirmed}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.{SoftwareVendorModel, VendorFilter}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.VendorFilter.*
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.views.html.ProductDetailsView
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.helpers.TestModels.softwareVendorModelBase
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.UserType
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.UserType.{SoleTraderOrLandlord, Agent => AgentUserType}

class ProductDetailsViewSpec extends ViewSpec with BeforeAndAfterEach with FeatureSwitching {

  import ProductDetailsPage._

  private val productDetailsView = app.injector.instanceOf[ProductDetailsView]

  private val softwareVendorModelFull = softwareVendorModelBase
    .copy(name = "abc full")
    .copy(filters = filterKeyToFilter.values.map(vf => vf -> Available).toMap)

  private val softwareVendorWithIntent = softwareVendorModelBase
    .copy(name = "abc minimal")
    .copy(filters = Map(
      SoleTrader -> Available, UkProperty -> Intended,
      UkDividends -> Intended, ForeignDividends -> Available, UkInterest -> Intended,
      StandardUpdatePeriods -> Available, CalendarUpdatePeriods -> Intended, FreeVersion -> Intended
    ))

  private val allFiltersPossibleToSelect =
    Some(allFilters.filterNot(
      Set(Agent, StandardUpdatePeriods, AveragingAdjustment, FosterCarer, TrustIncome, English).contains(_)
    ))

  private val filtersOnlyFromMinimalQuestionAnswers = Some(Seq(Individual, SoleTrader))

  override def beforeEach(): Unit = {
    super.beforeEach()
    enable(NewNonMandatedIncomeSources)
  }

  "ProductDetailsPage" when {
    "displaying unconfirmed features" should {
      val vendor = softwareVendorModelFull.copy(filters = softwareVendorModelFull.filters ++ Map(
        TrustsOrEstates -> ToBeConfirmed,
        AveragingRelief -> ToBeConfirmed,
        ResidenceAndFIGRegime -> ToBeConfirmed,
        FreeVersion -> ToBeConfirmed
      ))

      "show the grey tag and approved meaning in the status key" in {
        enable(NewNonMandatedIncomeSources)
        val document = createAndParseDocument(vendor)
        val row = document.select("table").first().select("tbody tr").last()
        row.select(".govuk-tag--grey").text() shouldBe toBeConfirmed
        row.select("td").text() shouldBe toBeConfirmedDescription
      }

      "display grey tags for new and existing features without restricting TBC to income tables" in {
        enable(NewNonMandatedIncomeSources)
        val document = createAndParseDocument(vendor)
        Seq(trustsOrEstates, averagingRelief, residenceAndFIGRegime, freeVersion).foreach { label =>
          val row = document.select(s"tbody tr:has(th:containsOwn($label))")
          row.size() shouldBe 1
          row.select(".govuk-tag--grey").text() shouldBe toBeConfirmed
        }
      }

      "put only selected requirements in the main tax-return table and the rest in other features" in {
        enable(NewNonMandatedIncomeSources)
        val document = createAndParseDocument(vendor, filters = Some(Seq(TrustsOrEstates, AveragingRelief)))
        val details = document.select("details")
        val main = document.clone()
        main.select("details").remove()

        Seq(trustsOrEstates, averagingRelief).foreach { label =>
          main.select(s"th:containsOwn($label)").size() shouldBe 1
          details.select(s"th:containsOwn($label)").size() shouldBe 0
        }

        main.select(s"th:containsOwn($residenceAndFIGRegime)").size() shouldBe 0
        details.select(s"tr:has(th:containsOwn($residenceAndFIGRegime)) .govuk-tag--grey")
          .text() shouldBe toBeConfirmed
      }

      "hide the new income source rows and TBC legend entry when the switch is disabled" in {
        disable(NewNonMandatedIncomeSources)
        val document = createAndParseDocument(vendor)
        val pageText = document.text()
        pageText should not include trustsOrEstates
        pageText should not include averagingRelief
        pageText should not include residenceAndFIGRegime
        pageText should not include toBeConfirmedDescription
        document.select("table").first().select("tbody tr").size() shouldBe 3
      }

      "show the new income source rows and TBC legend entry when the switch is enabled" in {
        enable(NewNonMandatedIncomeSources)
        val document = createAndParseDocument(vendor)
        val pageText = document.text()
        pageText should include(trustsOrEstates)
        pageText should include(averagingRelief)
        pageText should include(residenceAndFIGRegime)
        pageText should include(toBeConfirmedDescription)
      }

      "omit unconfirmed specifications from the plain-text specification list" in {
        val doc = createAndParseDocument(vendor.copy(filters = vendor.filters ++ Map(
          MacOS -> ToBeConfirmed, MicrosoftWindows -> Available, Android -> ToBeConfirmed
        )))
        val specifications = doc.select("dl.govuk-summary-list").text()
        specifications should include(microsoftWindows)
        specifications should not include macOs
        specifications should not include android
      }
    }


    def getTableHeader(table: Element, col: Int): Element = table.selectHead(s"thead > tr > th.govuk-table__header:nth-of-type($col)")

    def checkTableHeader(table: Element, col1: String, col2: String): Assertion = {
      getTableHeader(table, 1).text shouldBe col1
      getTableHeader(table, 2).text shouldBe col2
    }

    def checkRow(table: Element, row: Int, field: String, status: String): Assertion = {
      table.selectHead(s"tbody > tr:nth-child($row) > th:nth-child(1)").text shouldBe field
      table.selectHead(s"tbody > tr:nth-child($row) > td:nth-child(2)").text shouldBe status
    }

    def checkColumnWidthClasses(table: Element, firstColumnClass: String, secondColumnClass: String): Assertion = {
      table.selectHead(s"tbody > tr:nth-child(1) > th:nth-child(1)").classNames() should contain(firstColumnClass)
      table.selectHead(s"tbody > tr:nth-child(1) > td:nth-child(2)").classNames() should contain(secondColumnClass)
    }

    def checkColumnWidthClassesStatusMeaningsTable(table: Element): Assertion = {
      checkColumnWidthClasses(table, "govuk-!-width-one-third-override", "govuk-!-width-two-thirds-override")
    }

    def checkColumnWidthClassesFeatureStatusTable(table: Element): Assertion = {
      checkColumnWidthClasses(table, "govuk-!-width-two-thirds-override", "govuk-!-width-one-third-override")
    }

    "in static view and the vendor has everything ready now" which {

      def document: Document = createAndParseDocument(softwareVendorModelFull)

      def table(index: Int): Element = document.getTable(index)

      "have a title" in {
        document.title shouldBe s"""${softwareVendorModelFull.name} - ${PageContentBase.title} - GOV.UK"""
      }

      "display the vendor name heading" in {
        document.selectNth("h1", 1).text() shouldBe softwareVendorModelFull.name
      }

      "has link to the vendor website" in {
        val link = document.mainContent.select(".govuk-link").get(0)
        link.text shouldBe vendorLinkText(softwareVendorModelFull.name)
        link.attr("href") shouldBe softwareVendorModelFull.website
        link.attr("target") shouldBe "_blank"
      }


      "have a feature status meaning caption" in {
        document.selectNth("caption", 1).text shouldBe featureStatusHeading
      }

      "have a software features heading" in {
        document.selectNth("h2", 1).text shouldBe softwareFeaturesHeading
      }

      "have the correct quarterly updates title" in {
        document.selectNth("h2", 2).text shouldBe quarterlyUpdatesHeading
      }

      "have the correct tax return title" in {
        document.selectNth("h2", 3).text shouldBe taxReturnHeading
      }

      "display all tables with correct details" which {
        "use the correct classes for custom column widths" in {
          checkColumnWidthClassesStatusMeaningsTable(table(1))
          for (table <- Seq(table(2), table(3), table(4))) {
            checkColumnWidthClassesFeatureStatusTable(table)
          }
        }
        "has the correct table headings" in {
          checkTableHeader(table(1), featureStatusTitle, meaningTitle)
          checkTableHeader(table(2), featuresProvidedTitle, statusTitle)
          checkTableHeader(table(3), businessIncomeTitle, statusTitle)
          checkTableHeader(table(4), otherIncomeTitle, statusTitle)
        }

        "displays all the rows" in {
          checkRow(table(1), 1, readyNow, readyNowDescription)
          checkRow(table(1), 2, inDevelopment, inDevelopmentDescription)
          checkRow(table(1), 3, notIncluded, notIncludedDescription)

          checkRow(table(2), 1, freeVersion, readyNow)
          checkRow(table(2), 2, agent, readyNow)
          checkRow(table(2), 3, individual, readyNow)
          checkRow(table(2), 4, standardUpdatePeriods, readyNow)
          checkRow(table(2), 5, calendarUpdatePeriods, readyNow)
          checkRow(table(2), 6, recordKeeping, readyNow)
          checkRow(table(2), 7, bridging, readyNow)
          checkRow(table(2), 8, vat, readyNow)
          checkRow(table(2), 9, visual, readyNow)
          checkRow(table(2), 10, hearing, readyNow)
          checkRow(table(2), 11, motor, readyNow)
          checkRow(table(2), 12, cognitive, readyNow)
          checkRow(table(2), 13, hmrcAssist, readyNow)

          checkRow(table(3), 1, soleTrader, readyNow)
          checkRow(table(3), 2, ukProperty, readyNow)
          checkRow(table(3), 3, foreignProperty, readyNow)

          checkRow(table(4), 1, ukInterest, readyNow)
          checkRow(table(4), 2, employment, readyNow)
          checkRow(table(4), 3, ukDividends, readyNow)
          checkRow(table(4), 4, statePension, readyNow)
          checkRow(table(4), 5, privatePensionIncome, readyNow)
          checkRow(table(4), 6, partnerIncome, readyNow)
          checkRow(table(4), 7, foreignDividend, readyNow)
          checkRow(table(4), 8, foreignInterest, readyNow)
          checkRow(table(4), 9, trustsOrEstates, readyNow)
          checkRow(table(4), 10, privatePensionContribution, readyNow)
          checkRow(table(4), 11, cis, readyNow)
          checkRow(table(4), 12, charitableGiving, readyNow)
          checkRow(table(4), 13, cgt, readyNow)
          checkRow(table(4), 14, student, readyNow)
          checkRow(table(4), 15, marriage, readyNow)
          checkRow(table(4), 16, class2NIC, readyNow)
          checkRow(table(4), 17, childBenefitCharge, readyNow)
          checkRow(table(4), 18, averagingRelief, readyNow)
          checkRow(table(4), 19, residenceAndFIGRegime, readyNow)
        }
      }
    }

    "in static view and the vendor has features in development" which {

      def document: Document = createAndParseDocument(softwareVendorWithIntent)

      def table(index: Int): Element = document.getTable(index)

      "display the vendor name heading" in {
        document.selectNth("h1", 1).text() shouldBe softwareVendorWithIntent.name
      }

      "has a link to the vendor website" in {
        val link = document.mainContent.select(".govuk-link").get(0)
        link.text shouldBe vendorLinkText(softwareVendorWithIntent.name)
        link.attr("href") shouldBe softwareVendorWithIntent.website
        link.attr("target") shouldBe "_blank"
      }

      "have a feature status meaning caption" in {
        document.selectNth("caption", 1).text shouldBe featureStatusHeading
      }

      "have a software features heading" in {
        document.selectNth("h2", 1).text shouldBe softwareFeaturesHeading
      }

      "have the correct quarterly updates title" in {
        document.selectNth("h2", 2).text shouldBe quarterlyUpdatesHeading
      }

      "have the correct tax return title" in {
        document.selectNth("h2", 3).text shouldBe taxReturnHeading
      }

      "display all tables with correct details" which {
        "use the correct classes for custom column widths" in {
          checkColumnWidthClassesStatusMeaningsTable(table(1))
          for (table <- Seq(table(2), table(3), table(4))) {
            checkColumnWidthClassesFeatureStatusTable(table)
          }
        }

        "has the correct table headings" in {
          checkTableHeader(table(1), featureStatusTitle, meaningTitle)
          checkTableHeader(table(2), featuresProvidedTitle, statusTitle)
          checkTableHeader(table(3), businessIncomeTitle, statusTitle)
          checkTableHeader(table(4), otherIncomeTitle, statusTitle)
        }

        "displays the correct statuses" in {
          checkRow(table(1), 1, readyNow, readyNowDescription)
          checkRow(table(1), 2, inDevelopment, inDevelopmentDescription)
          checkRow(table(1), 3, notIncluded, notIncludedDescription)

          checkRow(table(2), 1, freeVersion, notIncluded)
          checkRow(table(2), 2, agent, notIncluded)
          checkRow(table(2), 3, individual, notIncluded)
          checkRow(table(2), 4, standardUpdatePeriods, readyNow)
          checkRow(table(2), 5, calendarUpdatePeriods, notIncluded)
          checkRow(table(2), 6, recordKeeping, notIncluded)
          checkRow(table(2), 7, bridging, notIncluded)
          checkRow(table(2), 8, vat, notIncluded)
          checkRow(table(2), 9, visual, notIncluded)
          checkRow(table(2), 10, hearing, notIncluded)
          checkRow(table(2), 11, motor, notIncluded)
          checkRow(table(2), 12, cognitive, notIncluded)
          checkRow(table(2), 13, hmrcAssist, notIncluded)

          checkRow(table(3), 1, soleTrader, readyNow)
          checkRow(table(3), 2, ukProperty, notIncluded)
          checkRow(table(3), 3, foreignProperty, notIncluded)

          checkRow(table(4), 1, ukInterest, inDevelopment)
          checkRow(table(4), 2, employment, notIncluded)
          checkRow(table(4), 3, ukDividends, inDevelopment)
          checkRow(table(4), 4, statePension, notIncluded)
          checkRow(table(4), 5, privatePensionIncome, notIncluded)
          checkRow(table(4), 6, partnerIncome, notIncluded)
          checkRow(table(4), 7, foreignDividend, readyNow)
          checkRow(table(4), 8, foreignInterest, notIncluded)
          checkRow(table(4), 9, trustsOrEstates, notIncluded)
          checkRow(table(4), 10, privatePensionContribution, notIncluded)
          checkRow(table(4), 11, cis, notIncluded)
          checkRow(table(4), 12, charitableGiving, notIncluded)
          checkRow(table(4), 13, cgt, notIncluded)
          checkRow(table(4), 14, student, notIncluded)
          checkRow(table(4), 15, marriage, notIncluded)
          checkRow(table(4), 16, class2NIC, notIncluded)
          checkRow(table(4), 17, childBenefitCharge, notIncluded)
          checkRow(table(4), 18, averagingRelief, notIncluded)
          checkRow(table(4), 19, residenceAndFIGRegime, notIncluded)
        }
      }
    }

    "in static view and the vendor does not have any features" which {

      def document: Document = createAndParseDocument(softwareVendorModelBase)

      def table(index: Int): Element = document.getTable(index)

      "have a title" in {
        document.title shouldBe s"""${softwareVendorModelBase.name} - ${PageContentBase.title} - GOV.UK"""
      }

      "display the vendor name heading" in {
        document.selectNth("h1", 1).text() shouldBe softwareVendorModelBase.name
      }

      "has a link to the vendor website" in {
        val link = document.mainContent.select(".govuk-link").get(0)
        link.text shouldBe vendorLinkText(softwareVendorModelBase.name)
        link.attr("href") shouldBe softwareVendorModelBase.website
        link.attr("target") shouldBe "_blank"
      }

      "have a feature status meaning caption" in {
        document.selectNth("caption", 1).text shouldBe featureStatusHeading
      }

      "have a software features heading" in {
        document.selectNth("h2", 1).text shouldBe softwareFeaturesHeading
      }

      "have the correct quarterly updates title" in {
        document.selectNth("h2", 2).text shouldBe quarterlyUpdatesHeading
      }

      "have the correct tax return title" in {
        document.selectNth("h2", 3).text shouldBe taxReturnHeading
      }

      "display all tables with correct details" which {
        "use the correct classes for custom column widths" in {
          checkColumnWidthClassesStatusMeaningsTable(table(1))
          for (table <- Seq(table(2), table(3), table(4))) {
            checkColumnWidthClassesFeatureStatusTable(table)
          }
        }

        "has the correct table headings" in {
          checkTableHeader(table(1), featureStatusTitle, meaningTitle)
          checkTableHeader(table(2), featuresProvidedTitle, statusTitle)
          checkTableHeader(table(3), businessIncomeTitle, statusTitle)
          checkTableHeader(table(4), otherIncomeTitle, statusTitle)
        }

        "displays all the rows" in {
          checkRow(table(1), 1, readyNow, readyNowDescription)
          checkRow(table(1), 2, inDevelopment, inDevelopmentDescription)
          checkRow(table(1), 3, notIncluded, notIncludedDescription)

          checkRow(table(2), 1, freeVersion, notIncluded)
          checkRow(table(2), 2, agent, notIncluded)
          checkRow(table(2), 3, individual, notIncluded)
          checkRow(table(2), 4, standardUpdatePeriods, notIncluded)
          checkRow(table(2), 5, calendarUpdatePeriods, notIncluded)
          checkRow(table(2), 6, recordKeeping, notIncluded)
          checkRow(table(2), 7, bridging, notIncluded)
          checkRow(table(2), 8, vat, notIncluded)
          checkRow(table(2), 9, visual, notIncluded)
          checkRow(table(2), 10, hearing, notIncluded)
          checkRow(table(2), 11, motor, notIncluded)
          checkRow(table(2), 12, cognitive, notIncluded)
          checkRow(table(2), 13, hmrcAssist, notIncluded)

          checkRow(table(3), 1, soleTrader, notIncluded)
          checkRow(table(3), 2, ukProperty, notIncluded)
          checkRow(table(3), 3, foreignProperty, notIncluded)

          checkRow(table(4), 1, ukInterest, notIncluded)
          checkRow(table(4), 2, employment, notIncluded)
          checkRow(table(4), 3, ukDividends, notIncluded)
          checkRow(table(4), 4, statePension, notIncluded)
          checkRow(table(4), 5, privatePensionIncome, notIncluded)
          checkRow(table(4), 6, partnerIncome, notIncluded)
          checkRow(table(4), 7, foreignDividend, notIncluded)
          checkRow(table(4), 8, foreignInterest, notIncluded)
          checkRow(table(4), 9, trustsOrEstates, notIncluded)
          checkRow(table(4), 10, privatePensionContribution, notIncluded)
          checkRow(table(4), 11, cis, notIncluded)
          checkRow(table(4), 12, charitableGiving, notIncluded)
          checkRow(table(4), 13, cgt, notIncluded)
          checkRow(table(4), 14, student, notIncluded)
          checkRow(table(4), 15, marriage, notIncluded)
          checkRow(table(4), 16, class2NIC, notIncluded)
          checkRow(table(4), 17, childBenefitCharge, notIncluded)
          checkRow(table(4), 18, averagingRelief, notIncluded)
          checkRow(table(4), 19, residenceAndFIGRegime, notIncluded)
        }
      }
    }


    "in personalised view when the user has selected all possible filters" which {

      def document: Document = createAndParseDocument(softwareVendorModelFull, filters = allFiltersPossibleToSelect)

      def table(index: Int): Element = document.getTable(index)

      "have a title" in {
        document.title shouldBe s"""${softwareVendorModelFull.name} - ${PageContentBase.title} - GOV.UK"""
      }

      "display the vendor name heading" in {
        document.selectNth("h1", 1).text() shouldBe softwareVendorModelFull.name
      }

      "has link to the vendor website" in {
        val link = document.mainContent.select(".govuk-link").get(0)
        link.text shouldBe vendorLinkText(softwareVendorModelFull.name)
        link.attr("href") shouldBe softwareVendorModelFull.website
        link.attr("target") shouldBe "_blank"
      }

      "have a feature status meaning caption" in {
        document.selectNth("caption", 1).text shouldBe featureStatusHeading
      }

      "have a main personalised heading" in {
        document.selectNth("h2", 1).text shouldBe mainPersonalisedHeading
      }

      "have a software features heading" in {
        document.selectNth("h2", 2).text shouldBe softwareFeaturesHeadingPersonalised
      }

      "have the correct quarterly updates title" in {
        document.selectNth("h2", 3).text shouldBe quarterlyUpdatesHeading
      }

      "have the correct tax return title" in {
        document.selectNth("h2", 4).text shouldBe taxReturnHeading
      }

      "display all tables with correct details" which {
        "use the correct classes for custom column widths" in {
          checkColumnWidthClassesStatusMeaningsTable(table(1))
          for (table <- Seq(table(2), table(3), table(4))) {
            checkColumnWidthClassesFeatureStatusTable(table)
          }
        }
        "has the correct table headings" in {
          checkTableHeader(table(1), featureStatusTitle, meaningTitle)
          checkTableHeader(table(2), featuresProvidedTitle, statusTitle)
          checkTableHeader(table(3), businessIncomeTitle, statusTitle)
          checkTableHeader(table(4), otherIncomeTitle, statusTitle)
        }

        "displays all the rows" in {
          checkRow(table(1), 1, readyNow, readyNowDescription)
          checkRow(table(1), 2, inDevelopment, inDevelopmentDescription)
          checkRow(table(1), 3, notIncluded, notIncludedDescription)

          checkRow(table(2), 1, freeVersion, readyNow)
          checkRow(table(2), 2, individual, readyNow)
          checkRow(table(2), 3, calendarUpdatePeriods, readyNow)
          checkRow(table(2), 4, recordKeeping, readyNow)
          checkRow(table(2), 5, bridging, readyNow)
          checkRow(table(2), 6, vat, readyNow)
          checkRow(table(2), 7, visual, readyNow)
          checkRow(table(2), 8, hearing, readyNow)
          checkRow(table(2), 9, motor, readyNow)
          checkRow(table(2), 10, cognitive, readyNow)
          checkRow(table(2), 11, hmrcAssist, readyNow)

          checkRow(table(3), 1, soleTrader, readyNow)
          checkRow(table(3), 2, ukProperty, readyNow)
          checkRow(table(3), 3, foreignProperty, readyNow)

          checkRow(table(4), 1, ukInterest, readyNow)
          checkRow(table(4), 2, employment, readyNow)
          checkRow(table(4), 3, ukDividends, readyNow)
          checkRow(table(4), 4, statePension, readyNow)
          checkRow(table(4), 5, privatePensionIncome, readyNow)
          checkRow(table(4), 6, partnerIncome, readyNow)
          checkRow(table(4), 7, foreignDividend, readyNow)
          checkRow(table(4), 8, foreignInterest, readyNow)
          checkRow(table(4), 9, trustsOrEstates, readyNow)
          checkRow(table(4), 10, privatePensionContribution, readyNow)
          checkRow(table(4), 11, cis, readyNow)
          checkRow(table(4), 12, charitableGiving, readyNow)
          checkRow(table(4), 13, cgt, readyNow)
          checkRow(table(4), 14, student, readyNow)
          checkRow(table(4), 15, marriage, readyNow)
          checkRow(table(4), 16, class2NIC, readyNow)
          checkRow(table(4), 17, childBenefitCharge, readyNow)
          checkRow(table(4), 18, averagingRelief, readyNow)
          checkRow(table(4), 19, residenceAndFIGRegime, readyNow)
        }
      }

      "have an 'other features to consider' section" which {

        def detailsElement: Element = document.selectNth("details", 1)
        
        "have the correct summary text" in {
          detailsElement.select("summary").text() shouldBe otherFeaturesDropDown
        }

        val detailsElementTable = detailsElement.getTable(1)

        "have an other software features heading" in {
          detailsElement.selectNth("h2", 1).text shouldBe softwareFeaturesHeadingOther
        }

        "display all tables with correct details" which {
          "use the correct classes for custom column widths" in {
            checkColumnWidthClassesFeatureStatusTable(detailsElementTable)
          }
          "has the correct table headings" in {
            checkTableHeader(detailsElementTable, featuresProvidedTitle, statusTitle)
          }

          "displays all the rows" in {
            checkRow(detailsElementTable, 1, agent, readyNow)
            checkRow(detailsElementTable, 2, standardUpdatePeriods, readyNow)
          }
        }
      }
    }

    "in personalised view when the user has only filters from minimal question answers" which {

      def document: Document = createAndParseDocument(softwareVendorModelFull, filters = filtersOnlyFromMinimalQuestionAnswers)

      def table(index: Int): Element = document.getTable(index)

      "have a title" in {
        document.title shouldBe s"""${softwareVendorModelFull.name} - ${PageContentBase.title} - GOV.UK"""
      }

      "display the vendor name heading" in {
        document.selectNth("h1", 1).text() shouldBe softwareVendorModelFull.name
      }

      "has link to the vendor website" in {
        val link = document.mainContent.select(".govuk-link").get(0)
        link.text shouldBe vendorLinkText(softwareVendorModelFull.name)
        link.attr("href") shouldBe softwareVendorModelFull.website
        link.attr("target") shouldBe "_blank"
      }

      "have a feature status meaning caption" in {
        document.selectNth("caption", 1).text shouldBe featureStatusHeading
      }

      "have a main personalised heading" in {
        document.selectNth("h2", 1).text shouldBe mainPersonalisedHeading
      }

      "have a software features heading" in {
        document.selectNth("h2", 2).text shouldBe softwareFeaturesHeadingPersonalised
      }

      "have the correct quarterly updates title" in {
        document.selectNth("h2", 3).text shouldBe quarterlyUpdatesHeading
      }

      "display all tables with correct details" which {
        "use the correct classes for custom column widths" in {
          checkColumnWidthClassesStatusMeaningsTable(table(1))
          for (table <- Seq(table(2), table(3))) {
            checkColumnWidthClassesFeatureStatusTable(table)
          }
        }
        "has the correct table headings" in {
          checkTableHeader(table(1), featureStatusTitle, meaningTitle)
          checkTableHeader(table(2), featuresProvidedTitle, statusTitle)
          checkTableHeader(table(3), businessIncomeTitle, statusTitle)
        }

        "displays all the rows" in {
          checkRow(table(1), 1, readyNow, readyNowDescription)
          checkRow(table(1), 2, inDevelopment, inDevelopmentDescription)
          checkRow(table(1), 3, notIncluded, notIncludedDescription)
          checkRow(table(2), 1, individual, readyNow)
          checkRow(table(3), 1, soleTrader, readyNow)
        }
      }

      "have an 'other features to consider' section" which {

        def detailsElement: Element = document.selectNth("details", 1)

        "have the correct summary text" in {
          detailsElement.select("summary").text() shouldBe otherFeaturesDropDown
        }

        def detailsElementTable(index: Int): Element = detailsElement.getTable(index)

        "have an other software features heading" in {
          detailsElement.selectNth("h2", 1).text shouldBe softwareFeaturesHeadingOther
        }

        "have an other quarterly update items heading" in {
          detailsElement.selectNth("h2", 2).text shouldBe quarterlyUpdatesHeadingOther
        }

        "have an tax return items heading" in {
          detailsElement.selectNth("h2", 3).text shouldBe taxReturnHeadingOther
        }

        "display all tables with correct details" which {
          "use the correct classes for custom column widths" in {
            for (table <- Seq(detailsElementTable(1), detailsElementTable(2), detailsElementTable(3))) {
              checkColumnWidthClassesFeatureStatusTable(table)
            }
          }
          "has the correct table headings" in {
            checkTableHeader(detailsElementTable(1), featuresProvidedTitle, statusTitle)
            checkTableHeader(detailsElementTable(2), businessIncomeTitle, statusTitle)
            checkTableHeader(detailsElementTable(3), otherIncomeTitle, statusTitle)
          }

          "displays all the rows" in {
            checkRow(detailsElementTable(1), 1, freeVersion, readyNow)
            checkRow(detailsElementTable(1), 2, agent, readyNow)
            checkRow(detailsElementTable(1), 3, standardUpdatePeriods, readyNow)
            checkRow(detailsElementTable(1), 4, calendarUpdatePeriods, readyNow)
            checkRow(detailsElementTable(1), 5, recordKeeping, readyNow)
            checkRow(detailsElementTable(1), 6, bridging, readyNow)
            checkRow(detailsElementTable(1), 7, vat, readyNow)
            checkRow(detailsElementTable(1), 8, visual, readyNow)
            checkRow(detailsElementTable(1), 9, hearing, readyNow)
            checkRow(detailsElementTable(1), 10, motor, readyNow)
            checkRow(detailsElementTable(1), 11, cognitive, readyNow)
            checkRow(detailsElementTable(1), 12, hmrcAssist, readyNow)

            checkRow(detailsElementTable(2), 1, ukProperty, readyNow)
            checkRow(detailsElementTable(2), 2, foreignProperty, readyNow)

            checkRow(detailsElementTable(3), 1, ukInterest, readyNow)
            checkRow(detailsElementTable(3), 2, employment, readyNow)
            checkRow(detailsElementTable(3), 3, ukDividends, readyNow)
            checkRow(detailsElementTable(3), 4, statePension, readyNow)
            checkRow(detailsElementTable(3), 5, privatePensionIncome, readyNow)
            checkRow(detailsElementTable(3), 6, partnerIncome, readyNow)
            checkRow(detailsElementTable(3), 7, foreignDividend, readyNow)
            checkRow(detailsElementTable(3), 8, foreignInterest, readyNow)
            checkRow(detailsElementTable(3), 9, trustsOrEstates, readyNow)
            checkRow(detailsElementTable(3), 10, privatePensionContribution, readyNow)
            checkRow(detailsElementTable(3), 11, cis, readyNow)
            checkRow(detailsElementTable(3), 12, charitableGiving, readyNow)
            checkRow(detailsElementTable(3), 13, cgt, readyNow)
            checkRow(detailsElementTable(3), 14, student, readyNow)
            checkRow(detailsElementTable(3), 15, marriage, readyNow)
            checkRow(detailsElementTable(3), 16, class2NIC, readyNow)
            checkRow(detailsElementTable(3), 17, childBenefitCharge, readyNow)
            checkRow(detailsElementTable(3), 18, averagingRelief, readyNow)
            checkRow(detailsElementTable(3), 19, residenceAndFIGRegime, readyNow)
          }
        }
      }
    }

    "display software specifications of the vendor" which {
      def document: Document = createAndParseDocument(softwareVendorModelFull)

      "have a software spec heading" in {
        document.select("h2").get(3).text shouldBe softwareSpecHeading
      }

      "render the correct rows when every spec is present" in {
        val specList = document.select("dl.govuk-summary-list").get(0)
        val rows = specList.select(".govuk-summary-list__row")
        rows.size shouldBe 4

        rows.get(0).select("dt").text() shouldBe softwareType
        rows.get(0).select("dd").text() shouldBe
          Seq(
            desktopBased,
            webBrowser
          ).mkString(" ")

        rows.get(1).select("dt").text() shouldBe compatibleWith
        rows.get(1).select("dd").text() shouldBe
          Seq(
            microsoftWindows,
            macOs,
            linux
          ).mkString(" ")

        rows.get(2).select("dt").text() shouldBe mobileApp
        rows.get(2).select("dd").text() shouldBe
          Seq(
            android,
            appleIOS
          ).mkString(" ")

        rows.get(3).select("dt").text() shouldBe language
        rows.get(3).select("dd").text() shouldBe
          Seq(
            english,
            welsh
          ).mkString(" ")
      }

      "not render the specs section when no specs are present or are intended" in {
        val docEmpty: Document = createAndParseDocument(softwareVendorModelBase.copy(filters = Map(
          DesktopApplication -> Intended, WebBrowser -> Intended, MacOS -> Intended, Apple -> Intended, English -> Intended
        )))
        val allSummaryLists = docEmpty.select("dl.govuk-summary-list")
        allSummaryLists.size shouldBe 0

        val specHeading = softwareSpecHeading
        docEmpty.select(s"h2:contains($specHeading)").size shouldBe 0
      }
    }

    "display the exit survey link" in {
      def document: Document = createAndParseDocument(softwareVendorModelFull)
      val link = document.mainContent.select(".govuk-link").get(3)
      link.text shouldBe ProductDetailsPage.exitSurveyLinkTitle
      link.attr("href") shouldBe ProductDetailsPage.exitSurveyLink
    }

    "display the getting started section" which {

      "for an individual (SoleTraderOrLandlord) user type" should {
        def document: Document = createAndParseDocument(softwareVendorModelFull, Some(SoleTraderOrLandlord))

        "has the getting started heading" in {
          document.select("h2").get(4).text shouldBe ProductDetailsPage.gettingStartedHeading
        }

        "has the getting started text" in {
          document.select(".app-getting-started-box > p").text shouldBe ProductDetailsPage.gettingStartedText
        }

        "has a link to sign up for MTD as an individual" in {
          val link = document.mainContent.select(".govuk-link").get(1)
          link.text shouldBe s"${ProductDetailsPage.gettingStartedSignUpIndividualText} (opens in new tab)"
          link.attr("href") shouldBe ProductDetailsPage.gettingStartedSignUpIndividualLink
          link.attr("target") shouldBe "_blank"
        }

        "has a link to authorise software" in {
          val link = document.mainContent.select(".govuk-link").get(2)
          link.text shouldBe s"${ProductDetailsPage.gettingStartedAuthoriseText} (opens in new tab)"
          link.attr("href") shouldBe ProductDetailsPage.gettingStartedAuthoriseLink
          link.attr("target") shouldBe "_blank"
        }
      }

      "for an agent user type" should {
        def document: Document = createAndParseDocument(softwareVendorModelFull, Some(AgentUserType))

        "has a link to sign up for MTD as an agent" in {
          val link = document.mainContent.select(".govuk-link").get(1)
          link.text shouldBe s"${ProductDetailsPage.gettingStartedSignUpAgentText} (opens in new tab)"
          link.attr("href") shouldBe ProductDetailsPage.gettingStartedSignUpAgentLink
          link.attr("target") shouldBe "_blank"
        }
      }

      "for an unspecified user type (no answer given)" should {
        def document: Document = createAndParseDocument(softwareVendorModelFull, None)

        "has a link to sign up for MTD for an unspecified user type" in {
          val link = document.mainContent.select(".govuk-link").get(1)
          link.text shouldBe s"${ProductDetailsPage.gettingStartedSignUpIndividualText} (opens in new tab)"
          link.attr("href") shouldBe ProductDetailsPage.gettingStartedSignUpIndividualLink
          link.attr("target") shouldBe "_blank"
        }
      }
    }
  }

  private def page(vendorModel: SoftwareVendorModel, userType: Option[UserType] = None, filters: Option[Seq[VendorFilter]] = None) =
    productDetailsView(vendorModel, testBackUrl, filters, userType)

  private def createAndParseDocument(vendorModel: SoftwareVendorModel, userType: Option[UserType] = None, filters: Option[Seq[VendorFilter]] = None): Document =
    Jsoup.parse(page(vendorModel, userType, filters).body)

  private def vendorLinkText(vendorName: String): String = s"Explore this software on the $vendorName website (opens in new tab)"

  object ProductDetailsPage {

    val exitSurveyLinkTitle = "Give feedback on this service (opens in new tab)"
    val exitSurveyLink = "http://localhost:9514/feedback/SOFTWAREMTDIT?useServiceNavigation"

    val featureStatusHeading = "What each feature status means"
    val mainPersonalisedHeading = "Based on the selections made"
    val softwareFeaturesHeading = "Software features"
    val softwareFeaturesHeadingPersonalised = "Software features needed"
    val softwareFeaturesHeadingOther = "Other features"
    val quarterlyUpdatesHeading = "What is needed for quarterly updates"
    val quarterlyUpdatesHeadingOther = "Other quarterly update income sources"
    val taxReturnHeading = "What is needed for tax returns"
    val taxReturnHeadingOther = "Other tax return income sources and items"
    val otherFeaturesDropDown = "Other features to consider"

    val featureStatusTitle = "Feature status"
    val meaningTitle = "Meaning"
    val featuresProvidedTitle = "Features provided"
    val businessIncomeTitle = "Business income sources"
    val otherIncomeTitle = "Other income sources and items"
    val applicationTypeTitle = "Software application type"
    val accessibilityTitle = "Accessibility features"
    val languageTitle = "Language"
    val statusTitle = "Status"


    val freeVersion = "Free version"
    val agent = "Agent software"
    val individual = "Individual software"
    val standardUpdatePeriods = "Standard update period (6 April to 5 April)"
    val calendarUpdatePeriods = "Calendar update period (1 April to 31 March)"
    val recordKeeping = "Software that creates digital records"
    val bridging = "Bridging software that connects to records"
    val vat = "Making Tax Digital for VAT"
    val visual = "Blindness or impaired vision"
    val hearing = "Deafness or impaired hearing"
    val motor = "Motor or physical difficulties"
    val cognitive = "Cognitive impairments"
    val hmrcAssist = "HMRC Assist (Submission Feedback)"

    val quarterlyUpdates = "Quarterly updates"
    val soleTrader = "Sole trader"
    val ukProperty = "UK property"
    val foreignProperty = "Foreign property"

    val cis = "Construction Industry Scheme"
    val cgt = "Capital Gains"
    val employment = "Employment (PAYE)"
    val foreignInterest = "Foreign interest"
    val foreignDividend = "Foreign dividends"
    val trustsOrEstates = "Trusts or estates income"
    val ukDividends = "UK dividends"
    val ukInterest = "UK interest"
    val charitableGiving = "Charitable giving"
    val student = "Student Loan"
    val class2NIC = "Voluntary Class 2 National Insurance"
    val childBenefitCharge = "High Income Child Benefit Charge"
    val averagingRelief = "Averaging relief"
    val residenceAndFIGRegime = "Residence and foreign income and gains (FIG) regime"
    val statePension = "State Pension income"
    val privatePensionIncome = "Private pension incomes"
    val privatePensionContribution = "Private pension contributions"
    val marriage = "Marriage Allowance"
    val partnerIncome = "Partner income from a partnership"

    val softwareSpecHeading = "Software specifications"
    val softwareType = "Software type"
    val compatibleWith = "Compatible with"
    val mobileApp = "Mobile App"
    val language = "Language"
    val desktopBased = "Desktop application"
    val webBrowser = "Web browser"
    val microsoftWindows = "Microsoft Windows"
    val macOs = "Mac OS"
    val linux = "Linux"
    val android = "Android"
    val appleIOS = "Apple iOS"
    val english = "English"
    val welsh = "Welsh"

    val readyNow = "Ready now"
    val inDevelopment = "In development"
    val notIncluded = "Not included"
    val toBeConfirmed = "To be confirmed"

    val readyNowDescription = "This feature is ready to use now."
    val inDevelopmentDescription = "The software provider has committed to building this in time for the 2026 to 2027 tax return."
    val notIncludedDescription = "This is not available in this software product."
    val toBeConfirmedDescription = "Visit the provider’s website to see if they plan to add this feature."

    val gettingStartedHeading = "Getting started with this software"
    val gettingStartedText = "The following will need to be completed, if not already done so:"
    val gettingStartedSignUpIndividualText = "sign up for Making Tax Digital for Income Tax"
    val gettingStartedSignUpIndividualLink = "https://www.gov.uk/guidance/sign-up-for-making-tax-digital-for-income-tax"
    val gettingStartedSignUpAgentText  = "sign up your client for Making Tax Digital for Income Tax"
    val gettingStartedSignUpAgentLink  = "https://www.gov.uk/guidance/sign-up-your-client-for-making-tax-digital-for-income-tax"
    val gettingStartedAuthoriseText = "authorise this software for HMRC"
    val gettingStartedAuthoriseLink = "https://www.gov.uk/guidance/use-making-tax-digital-for-income-tax/get-your-software-ready"
  }

}