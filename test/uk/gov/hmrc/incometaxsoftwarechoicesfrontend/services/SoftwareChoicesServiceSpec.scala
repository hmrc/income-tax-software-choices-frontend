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

package uk.gov.hmrc.incometaxsoftwarechoicesfrontend.services

import org.mockito.Mockito.when
import org.scalatest.BeforeAndAfterEach
import org.scalatestplus.mockito.MockitoSugar.mock
import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneAppPerSuite
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.config.AppConfig
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.FeatureStatus.{Available, Intended, NotApplicable, ToBeConfirmed}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.VendorFilter.*
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.VendorFilterGroups.userTypeFilters
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.*
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.requests.SessionDataRequest

import java.time.LocalDate

class SoftwareChoicesServiceSpec extends PlaySpec with GuiceOneAppPerSuite with BeforeAndAfterEach {

  implicit val appConfig: AppConfig = app.injector.instanceOf[AppConfig]
  implicit val mockRequest: SessionDataRequest[_] = mock[SessionDataRequest[_]]

  private def vendor(productId: Int, filters: Seq[VendorFilter]): SoftwareVendorModel = SoftwareVendorModel(
    productId = productId,
    name = s"Vendor_$productId",
    email = None,
    phone = None,
    website = "",
    filters = filters.map(vf => vf -> Available).toMap
  )

  private val allVendors = SoftwareVendors(
    lastUpdated = LocalDate.now,
    vendors = userTypeFilters.flatMap { userType => Seq(
      vendor(1, Seq(userType, QuarterlyUpdates, TaxReturn, SoleTrader, StandardUpdatePeriods)),
      vendor(2, Seq(userType, QuarterlyUpdates, SoleTrader, StandardUpdatePeriods)),
      vendor(3, Seq(userType, QuarterlyUpdates, TaxReturn, SoleTrader, UkProperty, StandardUpdatePeriods)),
      vendor(4, Seq(userType, QuarterlyUpdates, TaxReturn, UkProperty, StandardUpdatePeriods)),
      vendor(5, Seq(userType, QuarterlyUpdates, TaxReturn, OverseasProperty, StandardUpdatePeriods)),
      vendor(6, Seq(userType, QuarterlyUpdates, TaxReturn, OverseasProperty, CalendarUpdatePeriods, Welsh)),

    )}.toSeq ++ Seq(
      vendor(7, userTypeFilters.toSeq)
    )
  )

  private def intentVendor(productId: Int, name: String, filters: Map[VendorFilter, FeatureStatus]): SoftwareVendorModel = SoftwareVendorModel(
    productId = productId,
    name = name,
    email = None,
    phone = None,
    website = "",
    filters = filters
  )
 
  val mockDataService: DataService = mock[DataService]

  override def beforeEach(): Unit = {
    super.beforeEach()
    when(mockRequest.sessionId).thenReturn(
      "test-session-id"
    )
    when(mockDataService.getSoftwareVendors()).thenReturn(
      allVendors
    )
    when(mockRequest.userFilters).thenReturn(
      UserFilters(
        id = "test-id",
        answers = None,
        finalFilters = Seq.empty
      )
    )
  }

  val service = new SoftwareChoicesService(mockDataService)

  "getAllInOneVendors" should {

    "exclude Quarterly Submissions, Tax return and Fully Ready Now filters from filter list" in {
      val result = service.getAllInOneVendors(Seq(Individual, QuarterlyUpdates, TaxReturn, FullyReady))
      result.vendors.size mustBe 7
    }

    "include vendors which supports welsh" in {
      val result = service.getAllInOneVendors(Seq(Individual, QuarterlyUpdates, TaxReturn, Welsh))
      result.vendors.size mustBe 1
    }

    "not ignore question filters" in {
      val result = service.getAllInOneVendors(Seq(Agent, SoleTrader))
      result.vendors.size mustBe 3
    }

    "retain preferences filters" in {
      val result = service.getAllInOneVendors(Seq(Agent, FreeVersion))
      result.vendors.size mustBe 0
    }
    
    "randomised in same order of vendors when using same filters" in {
      val vendorsWthFilters = service.getAllInOneVendors(Seq(Individual, QuarterlyUpdates, TaxReturn))
      val vendorsWthSameFilters = service.getAllInOneVendors(Seq(Individual, QuarterlyUpdates, TaxReturn))

      vendorsWthSameFilters.vendors.map(_.productId) == vendorsWthFilters.vendors.map(_.productId) mustBe true
      vendorsWthSameFilters.vendors.map(_.productId).toSet mustBe vendorsWthFilters.vendors.map(_.productId).toSet
    }

    "get new randomised order when more vendors are added" in {
      val vendorsBeforeUpdate = service.getAllInOneVendors(Seq(Individual, QuarterlyUpdates, TaxReturn))

      val updatedVendors = allVendors.vendors ++ Seq(
        intentVendor(31, "Vendor 31", Map(Individual->Available, QuarterlyUpdates->Available, TaxReturn->Available, UkProperty->Available, StudentLoans->Available, StandardUpdatePeriods->Available, Visual->Available)),
        intentVendor(32, "Vendor 32", Map(Individual->Available, QuarterlyUpdates->Available, TaxReturn->Available, UkProperty->Available, StudentLoans->Available, StandardUpdatePeriods->Available, Visual->Available)),
      )
      when(mockDataService.getSoftwareVendors()).thenReturn(
        SoftwareVendors(
          lastUpdated = LocalDate.now,
          vendors = updatedVendors
        )
      )

      val vendorsAfterUpdate = service.getAllInOneVendors(Seq(Individual, QuarterlyUpdates, TaxReturn))
      vendorsAfterUpdate.vendors.size > vendorsBeforeUpdate.vendors.size mustBe true
      vendorsAfterUpdate.vendors.map(_.productId).toSet == vendorsBeforeUpdate.vendors.map(_.productId).toSet mustBe false
      vendorsAfterUpdate.vendors.map(_.productId).contains(31) mustBe true
      vendorsAfterUpdate.vendors.map(_.productId).contains(32) mustBe true
    }

    "retain randomised order when filters change" in {
      val vendorsWithFilters = service.getAllInOneVendors(Seq(Individual, QuarterlyUpdates, TaxReturn))
      vendorsWithFilters.vendors.map(_.productId).toSet mustBe Set(1,2,3,4,5,6,7)

      val vendorsDiffFilters = service.getAllInOneVendors(Seq(Individual, QuarterlyUpdates, TaxReturn, UkProperty))
      vendorsDiffFilters.vendors.map(_.productId).toSet mustBe Set(3,4)

      val vendorsOriginalFilters = service.getAllInOneVendors(Seq(Individual, QuarterlyUpdates, TaxReturn))

      vendorsOriginalFilters.vendors.map(_.productId) mustBe vendorsWithFilters.vendors.map(_.productId)
    }
    
    "randomised to different order of vendors when session is different" in {
      val vendorsInSession1 = service.getAllInOneVendors(Seq(Individual, QuarterlyUpdates, TaxReturn))
      vendorsInSession1.vendors.map(_.productId) mustBe List(2,4,6,3,1,5,7)

      when(mockRequest.sessionId).thenReturn(
        "test-session-id-2"
      )

      val vendorsInSession2 = service.getAllInOneVendors(Seq(Individual, QuarterlyUpdates, TaxReturn))
      vendorsInSession2.vendors.map(_.productId) mustBe List(1,3,4,2,7,5,6)
      vendorsInSession2.vendors.map(_.productId) == vendorsInSession1.vendors.map(_.productId) mustBe false
      vendorsInSession2.vendors.map(_.productId).toSet mustBe vendorsInSession1.vendors.map(_.productId).toSet
    }

    "return randomised order when vendors have same name" in {
      val updatedVendors = Seq(
        intentVendor(31, "Vendor 31", Map(Individual -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available, UkProperty -> Available, StudentLoans -> Available, StandardUpdatePeriods -> Available, Visual -> Available)),
        intentVendor(32, "Vendor 31", Map(Individual -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available, UkProperty -> Available, StudentLoans -> Available, StandardUpdatePeriods -> Available, Visual -> Available)),
        intentVendor(33, "Vendor 31", Map(Individual -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available, UkProperty -> Available, StudentLoans -> Available, StandardUpdatePeriods -> Available, Visual -> Available)),
        intentVendor(34, "Vendor 31", Map(Individual -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available, UkProperty -> Available, StudentLoans -> Available, StandardUpdatePeriods -> Available, Visual -> Available)),
      )
      when(mockDataService.getSoftwareVendors()).thenReturn(
        SoftwareVendors(
          lastUpdated = LocalDate.now,
          vendors = updatedVendors
        )
      )

      val result = service.getAllInOneVendors(Seq(Individual, QuarterlyUpdates, TaxReturn))
      result.vendors.size mustBe 4
      result.vendors.map(_.productId) mustBe List(34, 32, 33, 31)
    }
  }

  "getVendorsWithIntent" should {
    "exclude unavailable quarterly updates or selected business income with and without the ready-only filter" in {
      val filters: Map[VendorFilter, FeatureStatus] = Map(
        Individual -> Available, SoleTrader -> Available, UkProperty -> Available, OverseasProperty -> Available, QuarterlyUpdates -> Available,
        TaxReturn -> Available, TrustsOrEstates -> ToBeConfirmed
      )
      Seq(QuarterlyUpdates, SoleTrader, UkProperty, OverseasProperty).foreach { unavailable =>
        val selected = Seq(Individual, SoleTrader, UkProperty, OverseasProperty, TrustsOrEstates)
        Seq(filters - unavailable, filters + (unavailable -> NotApplicable), filters + (unavailable -> Intended)).foreach { vendorFilters =>
          val vendor = intentVendor(1, "Unavailable quarterly", vendorFilters)
          when(mockDataService.getSoftwareVendors()).thenReturn(
            SoftwareVendors(LocalDate.now, Seq(vendor))
          )
          Seq(Seq.empty, Seq(FullyReady)).foreach { readiness =>
            withClue(s"quarterly requirement=$unavailable, status=${vendorFilters.get(unavailable)}, filters=$readiness: ") {
              service.getVendorsWithIntent(selected ++ readiness) mustBe empty
            }
          }
          SoftwareChoicesService.matchFullyReadyOrToBeConfirmed(selected)(Seq(vendor)) mustBe empty
        }
      }
    }

    "apply generic filtering to unconfirmed quarterly data while keeping quarterly readiness unconfirmed" in {
      val filters: Map[VendorFilter, FeatureStatus] = Map(
        Individual -> Available, SoleTrader -> Available, QuarterlyUpdates -> Available,
        TaxReturn -> Available, TrustsOrEstates -> ToBeConfirmed
      )
      Seq(QuarterlyUpdates, SoleTrader).foreach { unconfirmed =>
        val vendor = intentVendor(1, "Unconfirmed quarterly", filters + (unconfirmed -> ToBeConfirmed))
        when(mockDataService.getSoftwareVendors()).thenReturn(SoftwareVendors(LocalDate.now, Seq(vendor)))
        Seq(Seq.empty, Seq(FullyReady)).foreach { readiness =>
          withClue(s"unconfirmed quarterly requirement=$unconfirmed, filters=$readiness: ") {
            val result = service.getVendorsWithIntent(Seq(Individual, SoleTrader, TrustsOrEstates) ++ readiness)
            result.map(_.vendor) mustBe Seq(vendor)
            result.head.quarterlyReady mustBe Some(false)
          }
        }
      }
    }

    "ignore unselected unconfirmed business income while accepting unconfirmed tax-return features" in {
      val filters: Map[VendorFilter, FeatureStatus] = Map(
        Individual -> Available, SoleTrader -> Available, UkProperty -> ToBeConfirmed,
        QuarterlyUpdates -> Available, TaxReturn -> Available, TrustsOrEstates -> ToBeConfirmed
      )
      val vendor = intentVendor(1, "Unconfirmed tax return", filters)
      when(mockDataService.getSoftwareVendors()).thenReturn(SoftwareVendors(LocalDate.now, Seq(vendor)))
      Seq(Seq.empty, Seq(FullyReady)).foreach { readiness =>
        val result = service.getVendorsWithIntent(Seq(Individual, SoleTrader, TrustsOrEstates) ++ readiness)
        result.map(_.vendor) mustBe Seq(vendor)
        result.head.quarterlyReady mustBe Some(true)
        result.head.eoyStatus mustBe Some(ToBeConfirmed)
      }
    }

    "include every combination of selected unconfirmed features, including with the ready-only filter" in {
      val newFeatures = Seq(TrustsOrEstates, AveragingRelief, ResidenceAndFIGRegime)
      val baseFilters: Map[VendorFilter, FeatureStatus] = Map(
        Individual -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available, SoleTrader -> Available
      )
      val unconfirmedVendor = intentVendor(1, "Unconfirmed vendor",
        baseFilters ++ newFeatures.map(_ -> ToBeConfirmed))
      when(mockDataService.getSoftwareVendors()).thenReturn(
        SoftwareVendors(LocalDate.now, Seq(unconfirmedVendor))
      )

      (1 to newFeatures.size).foreach { count =>
        newFeatures.combinations(count).foreach { selected =>
          Seq(Seq.empty, Seq(FullyReady)).foreach { readiness =>
            withClue(s"selected=$selected, filters=$readiness: ") {
              val result = service.getVendorsWithIntent(Seq(Individual, SoleTrader) ++ selected ++ readiness)
              result.map(_.vendor) mustBe Seq(unconfirmedVendor)
              result.head.eoyStatus mustBe Some(ToBeConfirmed)
              result.head.eoyReady mustBe Some(false)
              service.thereAreFullyReadyVendors(Seq(Individual, SoleTrader) ++ selected ++ readiness) mustBe false
            }
          }
        }
      }
    }

    "exclude a vendor if any selected requirement is missing or not included despite other unconfirmed features" in {
      val required = Seq(TrustsOrEstates, AveragingRelief, ResidenceAndFIGRegime, Employment)
      val filters: Map[VendorFilter, FeatureStatus] = Map(
        Individual -> Available, SoleTrader -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available
      ) ++ required.map(_ -> ToBeConfirmed)

      required.foreach { unsupported =>
        Seq(filters - unsupported, filters + (unsupported -> NotApplicable)).foreach { vendorFilters =>
          withClue(s"unsupported=$unsupported, status=${vendorFilters.get(unsupported)}: ") {
            when(mockDataService.getSoftwareVendors()).thenReturn(
              SoftwareVendors(LocalDate.now, Seq(intentVendor(1, "Incomplete vendor", vendorFilters)))
            )
            (1 to required.size).foreach { count =>
              required.combinations(count).filter(_.contains(unsupported)).foreach { selected =>
                Seq(Seq.empty, Seq(FullyReady)).foreach { readiness =>
                  withClue(s"selected=$selected, filters=$readiness: ") {
                    service.getVendorsWithIntent(Seq(Individual, SoleTrader) ++ selected ++ readiness) mustBe empty
                  }
                }
              }
            }
          }
        }
      }
    }

    "getToBeConfirmedFilterKeys" should {
      "return only selected filters that are to be confirmed" in {
        val filters: Map[VendorFilter, FeatureStatus] = Map(
          Individual -> Available,
          SoleTrader -> Available,
          TrustsOrEstates -> ToBeConfirmed,
          AveragingRelief -> Available,
          ResidenceAndFIGRegime -> ToBeConfirmed
        )
        when(mockDataService.getSoftwareVendors()).thenReturn(
          SoftwareVendors(LocalDate.now, Seq(intentVendor(1, "TBC vendor", filters)))
        )

        service.getToBeConfirmedFilterKeys(
          Seq(Individual, SoleTrader, TrustsOrEstates, AveragingRelief)
        ) mustBe Seq(TrustsOrEstates.key)
      }

      "return every selected filter that is to be confirmed" in {
        val filters: Map[VendorFilter, FeatureStatus] = Map(
          Individual -> Available,
          SoleTrader -> Available,
          TrustsOrEstates -> ToBeConfirmed,
          AveragingRelief -> ToBeConfirmed,
          ResidenceAndFIGRegime -> ToBeConfirmed
        )
        when(mockDataService.getSoftwareVendors()).thenReturn(
          SoftwareVendors(LocalDate.now, Seq(intentVendor(1, "TBC vendor", filters)))
        )

        service.getToBeConfirmedFilterKeys(
          Seq(Individual, SoleTrader, TrustsOrEstates, ResidenceAndFIGRegime)
        ) mustBe Seq(TrustsOrEstates.key, ResidenceAndFIGRegime.key)
      }
    }

    "return ready, unconfirmed and in-development vendors but exclude unsupported vendors for the same requirements" in {
      val base: Map[VendorFilter, FeatureStatus] = Map(
        Individual -> Available, SoleTrader -> Available, QuarterlyUpdates -> Available,
        TaxReturn -> Available, Employment -> Available
      )
      val vendors = Seq(
        intentVendor(1, "Ready", base + (TrustsOrEstates -> Available)),
        intentVendor(2, "Unconfirmed", base + (TrustsOrEstates -> ToBeConfirmed)),
        intentVendor(3, "In development", base + (TrustsOrEstates -> Intended)),
        intentVendor(4, "Missing", base),
        intentVendor(5, "Not included", base + (TrustsOrEstates -> NotApplicable))
      )
      when(mockDataService.getSoftwareVendors()).thenReturn(SoftwareVendors(LocalDate.now, vendors))
      val selected = Seq(Individual, SoleTrader, Employment, TrustsOrEstates)
      val results = service.getVendorsWithIntent(selected)
      results.map(result => result.vendor.productId -> result.eoyStatus).toMap mustBe Map(
        1 -> Some(Available), 2 -> Some(ToBeConfirmed), 3 -> Some(Intended)
      )
      val readyResults = service.getVendorsWithIntent(selected :+ FullyReady)
      readyResults.map(result => result.vendor.productId -> result.eoyStatus).toMap mustBe Map(
        1 -> Some(Available), 2 -> Some(ToBeConfirmed)
      )
    }

    "exclude a vendor with a missing or N/A tax return even when a selected income is unconfirmed" in {
      val base: Map[VendorFilter, FeatureStatus] = Map(
        Individual -> Available, SoleTrader -> Available, QuarterlyUpdates -> Available, TrustsOrEstates -> ToBeConfirmed
      )
      Seq(base, base + (TaxReturn -> NotApplicable)).foreach { filters =>
        withClue(s"tax return status: ${filters.get(TaxReturn)}: ") {
          when(mockDataService.getSoftwareVendors()).thenReturn(
            SoftwareVendors(LocalDate.now, Seq(intentVendor(1, "No tax return", filters)))
          )
          Seq(Seq.empty, Seq(FullyReady)).foreach { readiness =>
            service.getVendorsWithIntent(Seq(Individual, SoleTrader, TrustsOrEstates) ++ readiness) mustBe empty
          }
        }
      }
    }

    "show an unconfirmed tax-return status with no non-mandated income selected" in {
      val filters: Map[VendorFilter, FeatureStatus] = Map(
        Individual -> Available, SoleTrader -> Available, QuarterlyUpdates -> Available, TaxReturn -> ToBeConfirmed
      )
      when(mockDataService.getSoftwareVendors()).thenReturn(
        SoftwareVendors(LocalDate.now, Seq(intentVendor(1, "Unconfirmed tax return", filters)))
      )
      Seq(Seq.empty, Seq(FullyReady)).foreach { readiness =>
        val result = service.getVendorsWithIntent(Seq(Individual, SoleTrader) ++ readiness)
        result.map(_.eoyStatus) mustBe Seq(Some(ToBeConfirmed))
      }
    }

    "handle unconfirmed existing features generically and give TBC priority over in development" in {
      val filters: Map[VendorFilter, FeatureStatus] = Map(
        Individual -> ToBeConfirmed, SoleTrader -> Available, QuarterlyUpdates -> Available,
        TaxReturn -> Intended, Employment -> ToBeConfirmed, UkInterest -> Intended
      )
      when(mockDataService.getSoftwareVendors()).thenReturn(
        SoftwareVendors(LocalDate.now, Seq(intentVendor(1, "Mixed statuses", filters)))
      )
      val result = service.getVendorsWithIntent(Seq(Individual, SoleTrader, Employment, UkInterest))
      result.map(_.eoyStatus) mustBe Seq(Some(ToBeConfirmed))
      service.getVendorsWithIntent(Seq(Individual, SoleTrader, Employment, UkInterest, FullyReady)) mustBe empty
    }

    "exclude unsupported mandatory requirements even when selected income is unconfirmed" in {
      val filters: Map[VendorFilter, FeatureStatus] = Map(
        Individual -> Available, SoleTrader -> Intended, QuarterlyUpdates -> Available,
        TaxReturn -> Available, TrustsOrEstates -> ToBeConfirmed
      )
      when(mockDataService.getSoftwareVendors()).thenReturn(
        SoftwareVendors(LocalDate.now, Seq(intentVendor(1, "Unsupported business income", filters)))
      )
      service.getVendorsWithIntent(Seq(Individual, SoleTrader, TrustsOrEstates)) mustBe empty
    }

    "return 1 vendors if everything available and selected" in {
      when(mockDataService.getSoftwareVendors()).thenReturn(
        SoftwareVendors(
          lastUpdated = LocalDate.now,
          vendors = Seq(
            intentVendor(1, "Vendor 01", Map(Individual->Available, QuarterlyUpdates->Available, TaxReturn->Available, UkProperty->Available, StudentLoans->Available, StandardUpdatePeriods->Available, Visual->Available)),
            intentVendor(2, "Vendor 02", Map(
              Individual->Available, Agent->Available, QuarterlyUpdates->Available, TaxReturn->Available,
              SoleTrader->Available, UkProperty->Available, OverseasProperty->Available,
              UkInterest->Available, ConstructionIndustryScheme->Available, Employment->Available, UkDividends->Available,
              StatePensionIncome->Available, PrivatePensionIncome->Available, ForeignDividends->Available, ForeignInterest->Available,
              PaymentsIntoAPrivatePension->Available, CharitableGiving->Available, CapitalGainsTax->Available, StudentLoans->Available,
              MarriageAllowance->Available, VoluntaryClass2NationalInsurance->Available, HighIncomeChildBenefitCharge->Available,
              StandardUpdatePeriods->Available, CalendarUpdatePeriods->Available,
              FreeVersion->Available, Bridging->Available, Vat->Available,
              Visual->Available, Hearing->Available, Motor->Available, Cognitive->Available))
          )
        )
      )
      val result = service.getVendorsWithIntent(
        Seq(Individual, Agent, QuarterlyUpdates, TaxReturn, SoleTrader, UkProperty, OverseasProperty,
          UkInterest, ConstructionIndustryScheme, Employment, UkDividends,
          StatePensionIncome, PrivatePensionIncome, ForeignDividends, ForeignInterest,
          PaymentsIntoAPrivatePension, CharitableGiving, CapitalGainsTax, StudentLoans,
          MarriageAllowance, VoluntaryClass2NationalInsurance, HighIncomeChildBenefitCharge,
          StandardUpdatePeriods, CalendarUpdatePeriods,
          FreeVersion, Bridging, Vat,
          Visual, Hearing, Motor, Cognitive
        ))(appConfig)
      result.size mustBe 1
      result.head.vendor.name mustBe "Vendor 02"
      result.head.quarterlyReady mustBe Some(true)
      result.head.eoyReady mustBe Some(true)
    }
    
    "return vendors with Ready and In Development statuses" in {
      when(mockDataService.getSoftwareVendors()).thenReturn(
        SoftwareVendors(
          lastUpdated = LocalDate.now,
          vendors = Seq(
            intentVendor(1, "Vendor 01", Map(Individual->Available, QuarterlyUpdates->Available, TaxReturn->Available, UkProperty->Available, StudentLoans->Available, StandardUpdatePeriods->Available, Visual->Available)),
            intentVendor(2, "Vendor 02", Map(Individual->Available, QuarterlyUpdates->Available, TaxReturn->Available, UkProperty->Available, StudentLoans->Intended, StandardUpdatePeriods->Available, Visual->Available)),
            intentVendor(3, "Vendor 03", Map(Individual->Available, QuarterlyUpdates->Available, TaxReturn->Intended, UkProperty->Available, StudentLoans->Available, StandardUpdatePeriods->Available, Visual->Available))
          )
        )
      )
      val result = service.getVendorsWithIntent(Seq(Individual, TaxReturn, UkProperty, StudentLoans, StandardUpdatePeriods, Visual)).sortBy(_.vendor.productId)
      result.size mustBe 3
      result.head.vendor.name mustBe "Vendor 01"
      result.head.quarterlyReady mustBe Some(true)
      result.head.eoyReady mustBe Some(true)
      result(1).vendor.name mustBe "Vendor 02"
      result(1).quarterlyReady mustBe Some(true)
      result(1).eoyReady mustBe Some(false)
      result(2).vendor.name mustBe "Vendor 03"
      result(2).quarterlyReady mustBe Some(true)
      result(2).eoyReady mustBe Some(false)
    }
    
    "return vendors with Ready and Not included statuses" in {
      when(mockDataService.getSoftwareVendors()).thenReturn(
        SoftwareVendors(
          lastUpdated = LocalDate.now,
          vendors = Seq(
            intentVendor(1, "Vendor 01", Map(Individual->Available, QuarterlyUpdates->Available, UkProperty->Available, StudentLoans->Available, StandardUpdatePeriods->Available, Visual->Available))
          )
        )
      )
      val result = service.getVendorsWithIntent(Seq(Individual, TaxReturn, UkProperty, StandardUpdatePeriods, Visual))
      result.size mustBe 1
      result.head.vendor.name mustBe "Vendor 01"
      result.head.quarterlyReady mustBe Some(true)
      result.head.eoyReady mustBe None

    }
    
    "return empty Sequence when mandatory filters not done or are intended" in {
      when(mockDataService.getSoftwareVendors()).thenReturn(
        SoftwareVendors(
          lastUpdated = LocalDate.now,
          vendors = Seq(
            intentVendor(1, "Vendor 01", Map(Individual->Intended, QuarterlyUpdates->Available, TaxReturn->Available, UkProperty->Available, StudentLoans->Available, StandardUpdatePeriods->Available, Visual->Available)),
            intentVendor(2, "Vendor 02", Map(QuarterlyUpdates->Available, TaxReturn->Available, UkProperty->Available, StudentLoans->Available, StandardUpdatePeriods->Available, Visual->Available)),
            intentVendor(3, "Vendor 03", Map(Individual->Available, QuarterlyUpdates->Intended, TaxReturn->Available, UkProperty->Available, StudentLoans->Available, StandardUpdatePeriods->Available, Visual->Available)),
            intentVendor(4, "Vendor 04", Map(Individual->Available, TaxReturn->Available, UkProperty->Available, StudentLoans->Available, StandardUpdatePeriods->Available, Visual->Available)),
            intentVendor(5, "Vendor 05", Map(Individual->Available, QuarterlyUpdates->Available, TaxReturn->Available, UkProperty->Intended, StudentLoans->Available, StandardUpdatePeriods->Available, Visual->Available)),
            intentVendor(6, "Vendor 06", Map(Individual->Available, QuarterlyUpdates->Available, TaxReturn->Available, StudentLoans->Available, StandardUpdatePeriods->Available, Visual->Available)),
            intentVendor(7, "Vendor 07", Map(Individual->Available, QuarterlyUpdates->Available, TaxReturn->Available, UkProperty->Available, StudentLoans->Available, StandardUpdatePeriods->Intended, Visual->Available)),
            intentVendor(8, "Vendor 08", Map(Individual->Available, QuarterlyUpdates->Available, TaxReturn->Available, UkProperty->Available, StudentLoans->Available, Visual->Available)),
            intentVendor(9, "Vendor 09", Map(Individual->Available, QuarterlyUpdates->Available, TaxReturn->Available, UkProperty->Available, StudentLoans->Available, StandardUpdatePeriods->Available, Visual->Intended)),
            intentVendor(10, "Vendor 10", Map(Individual->Available, QuarterlyUpdates->Available, TaxReturn->Available, UkProperty->Available, StudentLoans->Available, StandardUpdatePeriods->Available)),
            intentVendor(11, "Vendor 11", Map(Individual->NotApplicable, QuarterlyUpdates->Available, TaxReturn->Available, UkProperty->Available, StudentLoans->Available, StandardUpdatePeriods->Available, Visual->Available))
          )
        )
      )
      val result = service.getVendorsWithIntent(Seq(Individual, UkProperty, StandardUpdatePeriods, Visual))
      result mustBe Seq.empty
    }

    "return 1 vendor if Partner Income is also selected" in {
      when(mockDataService.getSoftwareVendors()).thenReturn(
        SoftwareVendors(
          lastUpdated = LocalDate.now,
          vendors = Seq(
            intentVendor(1, "Vendor 01", Map(Individual -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available, UkProperty -> Available, StudentLoans -> Available, StandardUpdatePeriods -> Available, Visual -> Available)),
            intentVendor(2, "Vendor 02", Map(
              Individual -> Available, Agent -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available,
              SoleTrader -> Available, UkProperty -> Available, OverseasProperty -> Available,
              UkInterest -> Available, ConstructionIndustryScheme -> Available, Employment -> Available, UkDividends -> Available,
              StatePensionIncome -> Available, PrivatePensionIncome -> Available, ForeignDividends -> Available, ForeignInterest -> Available,
              PaymentsIntoAPrivatePension -> Available, CharitableGiving -> Available, CapitalGainsTax -> Available, StudentLoans -> Available,
              MarriageAllowance -> Available, VoluntaryClass2NationalInsurance -> Available, HighIncomeChildBenefitCharge -> Available,
              StandardUpdatePeriods -> Available, CalendarUpdatePeriods -> Available,
              FreeVersion -> Available, Bridging -> Available, Vat -> Available,
              Visual -> Available, Hearing -> Available, Motor -> Available, Cognitive -> Available)),
            intentVendor(3, "Vendor 03", Map(
              Individual -> Available, Agent -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available,
              SoleTrader -> Available, UkProperty -> Available, OverseasProperty -> Available,
              UkInterest -> Available, ConstructionIndustryScheme -> Available, Employment -> Available, UkDividends -> Available,
              StatePensionIncome -> Available, PrivatePensionIncome -> Available, ForeignDividends -> Available, ForeignInterest -> Available,
              PaymentsIntoAPrivatePension -> Available, CharitableGiving -> Available, CapitalGainsTax -> Available, StudentLoans -> Available,
              MarriageAllowance -> Available, VoluntaryClass2NationalInsurance -> Available, HighIncomeChildBenefitCharge -> Available,
              StandardUpdatePeriods -> Available, CalendarUpdatePeriods -> Available,
              PartnerIncome -> Available, TrustIncome -> Available, FosterCarer -> Available, AveragingAdjustment -> Available,
              FreeVersion -> Available, Bridging -> Available, Vat -> Available,
              Visual -> Available, Hearing -> Available, Motor -> Available, Cognitive -> Available))
          )
        )
      )
      val result = service.getVendorsWithIntent(
        Seq(Individual, Agent, QuarterlyUpdates, TaxReturn, SoleTrader, UkProperty, OverseasProperty,
          UkInterest, ConstructionIndustryScheme, Employment, UkDividends,
          StatePensionIncome, PrivatePensionIncome, ForeignDividends, ForeignInterest,
          PaymentsIntoAPrivatePension, CharitableGiving, CapitalGainsTax, StudentLoans,
          MarriageAllowance, VoluntaryClass2NationalInsurance, HighIncomeChildBenefitCharge,
          StandardUpdatePeriods, CalendarUpdatePeriods, 
          PartnerIncome, 
          FreeVersion, Bridging, Vat,
          Visual, Hearing, Motor, Cognitive
        ))
      result.size mustBe 1
      result.head.vendor.name mustBe "Vendor 03"
      result.head.quarterlyReady mustBe Some(true)
      result.head.eoyReady mustBe Some(true)
    }

    "return 1 vendors if HMRC Assist is selected" in {
      when(mockDataService.getSoftwareVendors()).thenReturn(
        SoftwareVendors(
          lastUpdated = LocalDate.now,
          vendors = Seq(
            intentVendor(1, "Vendor 01", Map(Individual -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available, UkProperty -> Available, StudentLoans -> Available, StandardUpdatePeriods -> Available, Visual -> Available)),
            intentVendor(2, "Vendor 02", Map(
              Individual -> Available, Agent -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available,
              SoleTrader -> Available, UkProperty -> Available, OverseasProperty -> Available,
              UkInterest -> Available, ConstructionIndustryScheme -> Available, Employment -> Available, UkDividends -> Available,
              StatePensionIncome -> Available, PrivatePensionIncome -> Available, ForeignDividends -> Available, ForeignInterest -> Available,
              PaymentsIntoAPrivatePension -> Available, CharitableGiving -> Available, CapitalGainsTax -> Available, StudentLoans -> Available,
              MarriageAllowance -> Available, VoluntaryClass2NationalInsurance -> Available, HighIncomeChildBenefitCharge -> Available,
              StandardUpdatePeriods -> Available, CalendarUpdatePeriods -> Available,
              FreeVersion -> Available, Bridging -> Available, Vat -> Available,
              Visual -> Available, Hearing -> Available, Motor -> Available, Cognitive -> Available,
              HMRCAssist -> Available)),
            intentVendor(3, "Vendor 03", Map(
              Individual -> Available, Agent -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available,
              SoleTrader -> Available, UkProperty -> Available, OverseasProperty -> Available,
              UkInterest -> Available, ConstructionIndustryScheme -> Available, Employment -> Available, UkDividends -> Available,
              StatePensionIncome -> Available, PrivatePensionIncome -> Available, ForeignDividends -> Available, ForeignInterest -> Available,
              PaymentsIntoAPrivatePension -> Available, CharitableGiving -> Available, CapitalGainsTax -> Available, StudentLoans -> Available,
              MarriageAllowance -> Available, VoluntaryClass2NationalInsurance -> Available, HighIncomeChildBenefitCharge -> Available,
              StandardUpdatePeriods -> Available, CalendarUpdatePeriods -> Available,
              PartnerIncome -> Available, TrustIncome -> Available, FosterCarer -> Available, AveragingAdjustment -> Available,
              FreeVersion -> Available, Bridging -> Available, Vat -> Available,
              Visual -> Available, Hearing -> Available, Motor -> Available, Cognitive -> Available))
          )
        )
      )
      val result = service.getVendorsWithIntent(
        Seq(Individual, Agent, QuarterlyUpdates, TaxReturn, SoleTrader, UkProperty, OverseasProperty,
          UkInterest, ConstructionIndustryScheme, Employment, UkDividends,
          StatePensionIncome, PrivatePensionIncome, ForeignDividends, ForeignInterest,
          PaymentsIntoAPrivatePension, CharitableGiving, CapitalGainsTax, StudentLoans,
          MarriageAllowance, VoluntaryClass2NationalInsurance, HighIncomeChildBenefitCharge,
          StandardUpdatePeriods, CalendarUpdatePeriods,
          FreeVersion, Bridging, Vat,
          Visual, Hearing, Motor, Cognitive,
          HMRCAssist
        ))
      result.size mustBe 1
      result.head.vendor.name mustBe "Vendor 02"
      result.head.quarterlyReady mustBe Some(true)
      result.head.eoyReady mustBe Some(true)
    }

    "return 1 vendors if Welsh is selected" in {
      when(mockDataService.getSoftwareVendors()).thenReturn(
        SoftwareVendors(
          lastUpdated = LocalDate.now,
          vendors = Seq(
            intentVendor(1, "Vendor 01", Map(Individual -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available, UkProperty -> Available, StudentLoans -> Available, StandardUpdatePeriods -> Available, Visual -> Available)),
            intentVendor(2, "Vendor 02", Map(
              Individual -> Available, Agent -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available,
              SoleTrader -> Available, UkProperty -> Available, OverseasProperty -> Available,
              UkInterest -> Available, ConstructionIndustryScheme -> Available, Employment -> Available, UkDividends -> Available,
              StatePensionIncome -> Available, PrivatePensionIncome -> Available, ForeignDividends -> Available, ForeignInterest -> Available,
              PaymentsIntoAPrivatePension -> Available, CharitableGiving -> Available, CapitalGainsTax -> Available, StudentLoans -> Available,
              MarriageAllowance -> Available, VoluntaryClass2NationalInsurance -> Available, HighIncomeChildBenefitCharge -> Available,
              StandardUpdatePeriods -> Available, CalendarUpdatePeriods -> Available,
              FreeVersion -> Available, Bridging -> Available, Vat -> Available,
              Visual -> Available, Hearing -> Available, Motor -> Available, Cognitive -> Available)),
            intentVendor(3, "Vendor 03", Map(
              Individual -> Available, Agent -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available,
              SoleTrader -> Available, UkProperty -> Available, OverseasProperty -> Available,
              UkInterest -> Available, ConstructionIndustryScheme -> Available, Employment -> Available, UkDividends -> Available,
              StatePensionIncome -> Available, PrivatePensionIncome -> Available, ForeignDividends -> Available, ForeignInterest -> Available,
              PaymentsIntoAPrivatePension -> Available, CharitableGiving -> Available, CapitalGainsTax -> Available, StudentLoans -> Available,
              MarriageAllowance -> Available, VoluntaryClass2NationalInsurance -> Available, HighIncomeChildBenefitCharge -> Available,
              StandardUpdatePeriods -> Available, CalendarUpdatePeriods -> Available,
              PartnerIncome -> Available,
              FreeVersion -> Available, Bridging -> Available, Vat -> Available,
              Visual -> Available, Hearing -> Available, Motor -> Available, Cognitive -> Available,
              Welsh -> Available))
          )
        )
      )
      val result = service.getVendorsWithIntent(
        Seq(Individual, Agent, QuarterlyUpdates, TaxReturn, SoleTrader, UkProperty, OverseasProperty,
          UkInterest, ConstructionIndustryScheme, Employment, UkDividends,
          StatePensionIncome, PrivatePensionIncome, ForeignDividends, ForeignInterest,
          PaymentsIntoAPrivatePension, CharitableGiving, CapitalGainsTax, StudentLoans,
          MarriageAllowance, VoluntaryClass2NationalInsurance, HighIncomeChildBenefitCharge,
          StandardUpdatePeriods, CalendarUpdatePeriods,
          FreeVersion, Bridging, Vat,
          Visual, Hearing, Motor, Cognitive,
          Welsh
        ))
      result.size mustBe 1
      result.head.vendor.name mustBe "Vendor 03"
      result.head.quarterlyReady mustBe Some(true)
      result.head.eoyReady mustBe Some(true)
    }

    "return 1 vendor if Welsh is selected but Intended" in {
      when(mockDataService.getSoftwareVendors()).thenReturn(
        SoftwareVendors(
          lastUpdated = LocalDate.now,
          vendors = Seq(
            intentVendor(1, "Vendor 01", Map(Individual -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available, UkProperty -> Available, StudentLoans -> Available, StandardUpdatePeriods -> Available, Visual -> Available)),
            intentVendor(2, "Vendor 02", Map(
              Individual -> Available, Agent -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available,
              SoleTrader -> Available, UkProperty -> Available, OverseasProperty -> Available,
              UkInterest -> Available, ConstructionIndustryScheme -> Available, Employment -> Available, UkDividends -> Available,
              StatePensionIncome -> Available, PrivatePensionIncome -> Available, ForeignDividends -> Available, ForeignInterest -> Available,
              PaymentsIntoAPrivatePension -> Available, CharitableGiving -> Available, CapitalGainsTax -> Available, StudentLoans -> Available,
              MarriageAllowance -> Available, VoluntaryClass2NationalInsurance -> Available, HighIncomeChildBenefitCharge -> Available,
              StandardUpdatePeriods -> Available, CalendarUpdatePeriods -> Available,
              FreeVersion -> Available, Bridging -> Available, Vat -> Available,
              Visual -> Available, Hearing -> Available, Motor -> Available, Cognitive -> Available,
              Welsh -> Available)),
            intentVendor(3, "Vendor 03", Map(
              Individual -> Available, Agent -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available,
              SoleTrader -> Available, UkProperty -> Available, OverseasProperty -> Available,
              UkInterest -> Available, ConstructionIndustryScheme -> Available, Employment -> Available, UkDividends -> Available,
              StatePensionIncome -> Available, PrivatePensionIncome -> Available, ForeignDividends -> Available, ForeignInterest -> Available,
              PaymentsIntoAPrivatePension -> Available, CharitableGiving -> Available, CapitalGainsTax -> Available, StudentLoans -> Available,
              MarriageAllowance -> Available, VoluntaryClass2NationalInsurance -> Available, HighIncomeChildBenefitCharge -> Available,
              StandardUpdatePeriods -> Available, CalendarUpdatePeriods -> Available,
              PartnerIncome -> Available,
              FreeVersion -> Available, Bridging -> Available, Vat -> Available,
              Visual -> Available, Hearing -> Available, Motor -> Available, Cognitive -> Available,
              Welsh -> Intended))
          )
        )
      )
      val result = service.getVendorsWithIntent(
        Seq(Individual, Agent, QuarterlyUpdates, TaxReturn, SoleTrader, UkProperty, OverseasProperty,
          UkInterest, ConstructionIndustryScheme, Employment, UkDividends,
          StatePensionIncome, PrivatePensionIncome, ForeignDividends, ForeignInterest,
          PaymentsIntoAPrivatePension, CharitableGiving, CapitalGainsTax, StudentLoans,
          MarriageAllowance, VoluntaryClass2NationalInsurance, HighIncomeChildBenefitCharge,
          StandardUpdatePeriods, CalendarUpdatePeriods,
          FreeVersion, Bridging, Vat,
          Visual, Hearing, Motor, Cognitive,
          Welsh
        ))
      result.size mustBe 1
      result.head.vendor.name mustBe "Vendor 02"
      result.head.quarterlyReady mustBe Some(true)
      result.head.eoyReady mustBe Some(true)
    }

    "return 1 vendor if English is selected but Intended" in {
      when(mockDataService.getSoftwareVendors()).thenReturn(
        SoftwareVendors(
          lastUpdated = LocalDate.now,
          vendors = Seq(
            intentVendor(1, "Vendor 01", Map(Individual -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available, UkProperty -> Available, StudentLoans -> Available, StandardUpdatePeriods -> Available, Visual -> Available)),
            intentVendor(2, "Vendor 02", Map(
              Individual -> Available, Agent -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available,
              SoleTrader -> Available, UkProperty -> Available, OverseasProperty -> Available,
              UkInterest -> Available, ConstructionIndustryScheme -> Available, Employment -> Available, UkDividends -> Available,
              StatePensionIncome -> Available, PrivatePensionIncome -> Available, ForeignDividends -> Available, ForeignInterest -> Available,
              PaymentsIntoAPrivatePension -> Available, CharitableGiving -> Available, CapitalGainsTax -> Available, StudentLoans -> Available,
              MarriageAllowance -> Available, VoluntaryClass2NationalInsurance -> Available, HighIncomeChildBenefitCharge -> Available,
              StandardUpdatePeriods -> Available, CalendarUpdatePeriods -> Available,
              FreeVersion -> Available, Bridging -> Available, Vat -> Available,
              Visual -> Available, Hearing -> Available, Motor -> Available, Cognitive -> Available,
              English -> Available)),
            intentVendor(3, "Vendor 03", Map(
              Individual -> Available, Agent -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available,
              SoleTrader -> Available, UkProperty -> Available, OverseasProperty -> Available,
              UkInterest -> Available, ConstructionIndustryScheme -> Available, Employment -> Available, UkDividends -> Available,
              StatePensionIncome -> Available, PrivatePensionIncome -> Available, ForeignDividends -> Available, ForeignInterest -> Available,
              PaymentsIntoAPrivatePension -> Available, CharitableGiving -> Available, CapitalGainsTax -> Available, StudentLoans -> Available,
              MarriageAllowance -> Available, VoluntaryClass2NationalInsurance -> Available, HighIncomeChildBenefitCharge -> Available,
              StandardUpdatePeriods -> Available, CalendarUpdatePeriods -> Available,
              PartnerIncome -> Available,
              FreeVersion -> Available, Bridging -> Available, Vat -> Available,
              Visual -> Available, Hearing -> Available, Motor -> Available, Cognitive -> Available,
              English -> Intended))
          )
        )
      )
      val result = service.getVendorsWithIntent(
        Seq(Individual, Agent, QuarterlyUpdates, TaxReturn, SoleTrader, UkProperty, OverseasProperty,
          UkInterest, ConstructionIndustryScheme, Employment, UkDividends,
          StatePensionIncome, PrivatePensionIncome, ForeignDividends, ForeignInterest,
          PaymentsIntoAPrivatePension, CharitableGiving, CapitalGainsTax, StudentLoans,
          MarriageAllowance, VoluntaryClass2NationalInsurance, HighIncomeChildBenefitCharge,
          StandardUpdatePeriods, CalendarUpdatePeriods,
          FreeVersion, Bridging, Vat,
          Visual, Hearing, Motor, Cognitive,
          English
        ))
      result.size mustBe 1
      result.head.vendor.name mustBe "Vendor 02"
      result.head.quarterlyReady mustBe Some(true)
      result.head.eoyReady mustBe Some(true)
    }

    "return only vendors that are fully ready when readiness filter applied" when {
      val vendorsInDevelopment = Seq(
        intentVendor(10, "Vendor 10", Map(Individual -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available, SoleTrader -> Available, StudentLoans -> Intended)),
        intentVendor(11, "Vendor 11", Map(Individual -> Available, QuarterlyUpdates -> Available, TaxReturn -> Intended, SoleTrader -> Available, StudentLoans -> Available)),
        intentVendor(12, "Vendor 12", Map(Individual -> Available, QuarterlyUpdates -> Available, TaxReturn -> Available, SoleTrader -> Available, StudentLoans -> NotApplicable)),
      )

      "there are matching vendors with features In Development" in {
        when(mockDataService.getSoftwareVendors()).thenReturn(allVendors.copy(vendors = allVendors.vendors ++ vendorsInDevelopment))

        val result = service.getVendorsWithIntent(Seq(Individual, SoleTrader, QuarterlyUpdates, TaxReturn, StudentLoans))
        val resultWithFullyReady = service.getVendorsWithIntent(Seq(Individual, SoleTrader, QuarterlyUpdates, TaxReturn, StudentLoans, FullyReady))

        result.size mustBe 2
        resultWithFullyReady.size mustBe 0
      }

      "there are matching vendors with features Not Included" in {
        when(mockDataService.getSoftwareVendors()).thenReturn(allVendors.copy(vendors = allVendors.vendors ++ vendorsInDevelopment))

        val result = service.getVendorsWithIntent(Seq(Individual, SoleTrader, QuarterlyUpdates, TaxReturn))
        val resultWithFullyReady = service.getVendorsWithIntent(Seq(Individual, SoleTrader, QuarterlyUpdates, TaxReturn, FullyReady))

        result.size mustBe 6
        resultWithFullyReady.size mustBe 4
      }
    }
  }
}
