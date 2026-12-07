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

package uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models

import org.scalatestplus.play.PlaySpec
import play.api.libs.json.*
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.helpers.TestModels.{softwareVendorModelBase, fullSoftwareVendorModel}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.FeatureStatus.*
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.VendorFilter.*

class SoftwareVendorModelSpec extends PlaySpec {

  val fullJson: JsObject = Json.obj(
    "productId" -> 0,
    "name" -> "software vendor name",
    "email" -> "test@software-vendor-name.com",
    "phone" -> "00000 000 000",
    "website" -> "software-vendor-name.com",
    "filters" -> Json.obj(
      FreeVersion.key -> Available.key,
      Visual.key -> Available.key,
      Hearing.key -> Available.key,
      Motor.key -> Available.key,
      Cognitive.key -> Available.key
    ),
    "accessibilityStatementLink" -> "software-vendor-accessibility.com"
  )

  "SoftwareVendorModel" must {
    "require confirmed availability for quarterly updates and selected business income" in {
      val vendor = softwareVendorModelBase.copy(filters = Map(
        SoleTrader -> ToBeConfirmed, UkProperty -> Available, QuarterlyUpdates -> Available
      ))
      vendor.isQuarterlyReady(Seq(SoleTrader)) mustBe false
      vendor.isQuarterlyReady(Seq(UkProperty)) mustBe true
      vendor.isQuarterlyReady(Seq(OverseasProperty)) mustBe false
      vendor.copy(filters = vendor.filters + (QuarterlyUpdates -> ToBeConfirmed))
        .isQuarterlyReady(Seq(UkProperty)) mustBe false
    }

    "read the new features with data-driven statuses without replacing legacy keys" in {
      val filters = Json.obj(
        TrustsOrEstates.key -> ToBeConfirmed.key,
        AveragingRelief.key -> Available.key,
        ResidenceAndFIGRegime.key -> Intended.key,
        TrustIncome.key -> Available.key,
        AveragingAdjustment.key -> Intended.key,
        Employment.key -> ToBeConfirmed.key
      )
      val result = (fullJson ++ Json.obj("filters" -> filters)).as[SoftwareVendorModel]
      result.filters mustBe Map(
        TrustsOrEstates -> ToBeConfirmed,
        AveragingRelief -> Available,
        ResidenceAndFIGRegime -> Intended,
        TrustIncome -> Available,
        AveragingAdjustment -> Intended,
        Employment -> ToBeConfirmed
      )
    }

    "calculate tax-return status from selected requirements" when {
      val vendor = softwareVendorModelBase.copy(filters = Map(
        TaxReturn -> Available,
        Employment -> Intended,
        TrustsOrEstates -> ToBeConfirmed,
        AveragingRelief -> Available,
        ResidenceAndFIGRegime -> NotApplicable
      ))

      "no unconfirmed requirement is selected" in {
        vendor.eoyStatus(Seq(AveragingRelief)) mustBe Some(Available)
        vendor.eoyStatus(Seq(Employment)) mustBe Some(Intended)
      }

      "an unconfirmed requirement overrides an in-development requirement" in {
        vendor.eoyStatus(Seq(Employment, TrustsOrEstates)) mustBe Some(ToBeConfirmed)
      }

      "an existing feature is unconfirmed" in {
        vendor.copy(filters = vendor.filters + (Employment -> ToBeConfirmed))
          .eoyStatus(Seq(Employment)) mustBe Some(ToBeConfirmed)
      }

      "the tax-return feature itself is unconfirmed" in {
        vendor.copy(filters = vendor.filters + (TaxReturn -> ToBeConfirmed))
          .eoyStatus(Seq(Employment)) mustBe Some(ToBeConfirmed)
      }

      "the tax-return feature is unconfirmed without selected non-mandated requirements" in {
        vendor.copy(filters = vendor.filters + (TaxReturn -> ToBeConfirmed))
          .eoyStatus(Seq.empty) mustBe Some(ToBeConfirmed)
      }

      "an unselected unconfirmed feature does not affect a ready tax return" in {
        vendor.eoyStatus(Seq(AveragingRelief)) mustBe Some(Available)
        vendor.eoyStatus(Seq.empty) mustBe Some(Available)
      }

      "the tax-return feature is missing or not included despite a selected unconfirmed feature" in {
        Seq(vendor.filters - TaxReturn, vendor.filters + (TaxReturn -> NotApplicable)).foreach { filters =>
          withClue(s"tax return status: ${filters.get(TaxReturn)}: ") {
            vendor.copy(filters = filters).eoyStatus(Seq(TrustsOrEstates)) mustBe Some(NotApplicable)
          }
        }
      }

      "a required feature is missing or not included" in {
        vendor.eoyStatus(Seq(TrustsOrEstates, ResidenceAndFIGRegime)) mustBe Some(NotApplicable)
        vendor.eoyStatus(Seq(TrustsOrEstates, UkInterest)) mustBe Some(NotApplicable)
      }

      "tax returns are not included and no non-mandated requirement is selected" in {
        vendor.copy(filters = Map.empty).eoyStatus(Seq.empty) mustBe None
      }
    }

    "read from json correctly" when {
      "the json is complete" in {
        Json.fromJson[SoftwareVendorModel](fullJson) mustBe JsSuccess(fullSoftwareVendorModel)
      }

      "the json has no contact details" in {
        Json.fromJson[SoftwareVendorModel](
          fullJson - "email" - "phone"
        ) mustBe JsSuccess(fullSoftwareVendorModel.copy(email = None, phone = None))
      }

      "the json has no filter options" in {
        Json.fromJson[SoftwareVendorModel](
          fullJson - "filters" ++ Json.obj("filters" -> Json.obj())
        ) mustBe JsSuccess(fullSoftwareVendorModel.copy(filters = Map.empty))
      }

      "there is no accessibility statement link" in {
        Json.fromJson[SoftwareVendorModel](
          fullJson - "accessibilityStatementLink"
        ) mustBe JsSuccess(fullSoftwareVendorModel.copy(accessibilityStatementLink = None))
      }
    }

    "fail to read json" when {
      "productId is missing" in {
        val json: JsObject = fullJson - "productId"
        Json.fromJson[SoftwareVendorModel](json) mustBe JsError(JsPath \ "productId", "error.path.missing")
      }

      "name is missing" in {
        val json: JsObject = fullJson - "name"
        Json.fromJson[SoftwareVendorModel](json) mustBe JsError(JsPath \ "name", "error.path.missing")
      }

      "website is missing" in {
        val json: JsObject = fullJson - "website"
        Json.fromJson[SoftwareVendorModel](json) mustBe JsError(JsPath \ "website", "error.path.missing")
      }

      "filters is missing" in {
        val json: JsObject = fullJson - "filters"
        Json.fromJson[SoftwareVendorModel](json) mustBe JsError(JsPath \ "filters", "error.path.missing")
      }
    }

    "search for filters and order the results correctly" should {
      def getVendorModel(vendorFilters: Map[VendorFilter, FeatureStatus]): SoftwareVendorModel =
        softwareVendorModelBase.copy(
          filters = vendorFilters,
        )

      "find no matches when a selection of elements is present in the list but not in the vendor" in {
        val vendorFilters: Map[VendorFilter, FeatureStatus] = Map(Visual -> Available, Hearing -> Available)
        val searchFilters: Set[VendorFilter] = Set(Motor, Cognitive)
        val model: SoftwareVendorModel = getVendorModel(vendorFilters)
        model.orderedFilterSubset(searchFilters) mustBe Map.empty
      }

      "find a match when a single element is present both in the vendor and in the list" in {
        val vendorFilters: Map[VendorFilter, FeatureStatus] = Map(Motor -> Available, Cognitive -> Available, Visual -> Available)
        val searchFilters: Set[VendorFilter] = Set(Visual, Hearing)
        val model: SoftwareVendorModel = getVendorModel(vendorFilters)
        model.orderedFilterSubset(searchFilters) mustBe Map(Visual -> Available)
      }

      "find and correctly order a selection of elements which are present in the vendor and  the list" in {
        val vendorFilters: Map[VendorFilter, FeatureStatus] = Map(
          Motor -> Available, Cognitive -> Available, Visual -> Available, Hearing -> Available
        )
        val searchFilters: Set[VendorFilter] = Set(Motor, Cognitive, Visual, Hearing)
        val model: SoftwareVendorModel = getVendorModel(vendorFilters)
        val expectedResults = Map(Motor -> Available, Cognitive -> Available, Visual -> Available, Hearing -> Available).toSeq.sortBy(_._1.priority).toMap
        model.orderedFilterSubset(searchFilters) mustBe expectedResults
      }
    }

    val model = softwareVendorModelBase.copy(
      filters = Map(
        Individual -> Available,
        Agent -> Available,
        SoleTrader -> Available
      )
    )

    "mustHaveAtAll" should {
      "return true if model contains all filters" in {
        model.mustHaveAll(Seq(Individual, Agent)) mustBe true
      }

      "return false if model does not contain all filters" in {
        model.mustHaveAll(Seq(Individual, FreeTrial, FreeVersion)) mustBe false
      }
    }

    "mustHaveOption" should {
      "return true if model contains filter" in {
        model.mustHaveOption(Some(Individual)) mustBe true
      }

      "return true if no filters to check" in {
        model.mustHaveOption(None) mustBe true
      }

      "return false if model does not contain filter" in {
        model.mustHaveOption(Some(FreeVersion)) mustBe false
      }
    }

    "mustHaveAtLeast" should {
      "return true if model contains one filter" in {
        model.mustHaveAtLeast(Seq(Individual, FreeTrial)) mustBe true
      }

      "return true if model contains all filters" in {
        model.mustHaveAtLeast(Seq(Individual, Agent, SoleTrader)) mustBe true
      }

      "return false if model does not contain any filters" in {
        model.mustHaveAtLeast(Seq(FreeVersion, FreeTrial)) mustBe false
      }
    }
  }
}
