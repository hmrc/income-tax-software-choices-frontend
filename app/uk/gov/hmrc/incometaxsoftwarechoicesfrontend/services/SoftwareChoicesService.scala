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

import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.config.AppConfig
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.VendorFilter.*
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.VendorFilterGroups.*
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.requests.SessionDataRequest
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.{SoftwareVendorModel, SoftwareVendors, VendorFilter, VendorFilterGroups}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.viewmodels.VendorSuitabilityViewModel

import java.security.MessageDigest
import javax.inject.{Inject, Singleton}

@Singleton
class SoftwareChoicesService @Inject()(dataService: DataService) {

  def softwareVendors: SoftwareVendors =
    dataService.getSoftwareVendors()

  def getSoftwareVendor(productId: Int): Option[SoftwareVendorModel] = {
    softwareVendors
      .vendors
      .collectFirst {
        case vendor if vendor.productId == productId => vendor
      }
  }

  def getVendorsWithIntent(finalFilters: Seq[VendorFilter])
                          (implicit appConfig: AppConfig, request: SessionDataRequest[_]): Seq[VendorSuitabilityViewModel] = {

    val allPotentialVendorsInRandOrder = getAllInOneVendors(finalFilters)

    val mandatoryFilters = finalFilters.filter(mandatoryFilterGroup.contains) ++ Seq(QuarterlyUpdates)
    val qualifyingVendors = SoftwareChoicesService.matchAvailableOrToBeConfirmedFilter(mandatoryFilters)(allPotentialVendorsInRandOrder.vendors)

    val nonMandatoryFilters = finalFilters.filter(nonMandatedIncomeGroup.contains)

    val matchingVendors = if (nonMandatoryFilters.isEmpty) {
      qualifyingVendors
    } else {
      SoftwareChoicesService.matchAvailableIntendedOrToBeConfirmedFilter(nonMandatoryFilters ++ Seq(TaxReturn))(qualifyingVendors)
    }

    val vendorsToDisplay = if (finalFilters.contains(FullyReady)) {
      SoftwareChoicesService.matchFullyReadyOrToBeConfirmed(finalFilters)(matchingVendors)
    } else {
      matchingVendors
    }

    vendorsToDisplay.map(vendor =>
      VendorSuitabilityViewModel(
        vendor = vendor,
        quarterlyReady = Some(vendor.isQuarterlyReady(finalFilters)),
        eoyStatus = vendor.eoyStatus(finalFilters)
      ))
  }

  def thereAreFullyReadyVendors(finalFilters: Seq[VendorFilter])
                               (implicit appConfig: AppConfig, request: SessionDataRequest[_]): Boolean = {

    val allPotentialVendorsInRandOrder = getAllInOneVendors(finalFilters)

    val mandatoryFilters = finalFilters.filter(mandatoryFilterGroup.contains) ++ Seq(QuarterlyUpdates)
    val qualifyingVendors = SoftwareChoicesService.matchAvailableFilter(mandatoryFilters)(allPotentialVendorsInRandOrder.vendors)

    val nonMandatoryFilters = finalFilters.filter(nonMandatedIncomeGroup.contains)

    val matchingVendors = if (nonMandatoryFilters.isEmpty) {
      qualifyingVendors
    } else {
      SoftwareChoicesService.matchAvailableOrIntendedFilter(nonMandatoryFilters ++ Seq(TaxReturn))(qualifyingVendors)
    }

    val vendorsToDisplay = if (finalFilters.contains(FullyReady)) {
      SoftwareChoicesService.matchFullyReady(finalFilters)(matchingVendors)
    } else {
      matchingVendors
    }

    vendorsToDisplay.nonEmpty
  }

  def getAllInOneVendors(finalFilters: Seq[VendorFilter])(implicit appConfig: AppConfig, request: SessionDataRequest[_]): SoftwareVendors = {
    val vendors = softwareVendors
    val selectedFilters = finalFilters.filterNot(_.eq(TaxReturn)).filterNot(_.eq(QuarterlyUpdates)).filterNot(_.eq(FullyReady))

    val randomisedVendors = vendors.copy(vendors = randomShuffle(vendors.vendors, request.sessionId))
    val orderedMatchingVendors = SoftwareChoicesService.matchFilter(selectedFilters)(randomisedVendors.vendors)
    vendors.copy(vendors = orderedMatchingVendors)
  }

  private def randomShuffle(vendors: Seq[SoftwareVendorModel], sessionId: String): Seq[SoftwareVendorModel] = {
    def generateHash(inputString: String): String = {
      val messageDigest = MessageDigest.getInstance("MD5")
      messageDigest.digest(inputString.getBytes("UTF-8")).map("%02x".format(_)).mkString
    }
    vendors.sortBy(vendor => generateHash(s"$sessionId-${vendor.productId}"))
  }
  
  def getToBeConfirmedFilterKeys(finalFilters: Seq[VendorFilter])(implicit appConfig: AppConfig, request: SessionDataRequest[_]): Seq[String] = {
    getAllInOneVendors(finalFilters).vendors.flatMap { vendor =>
      finalFilters.filter { filter =>
        val status = vendor.getFeatureStatus(filter)
        status.isToBeConfirmed
      }
    }.distinct.map(_.key)
    
  }
}

object SoftwareChoicesService {

  private[services] def matchFilter(filters: Seq[VendorFilter])(vendors: Seq[SoftwareVendorModel]) =
    vendors.filter(vendor => filters.forall(vendor.filters.contains))

  private[services] def matchAvailableFilter(filters: Seq[VendorFilter])(vendors: Seq[SoftwareVendorModel]) = {
    vendors.filter(vendor => filters.forall(filter => vendor.getFeatureStatus(filter).isAvailable))
  }

  private[services] def matchAvailableOrToBeConfirmedFilter(filters: Seq[VendorFilter])(vendors: Seq[SoftwareVendorModel]) = {
    vendors.filter(vendor => filters.forall(filter => vendor.getFeatureStatus(filter).isAvailableOrToBeConfirmed))
  }

  private[services] def matchFullyReady(filters: Seq[VendorFilter])(vendors: Seq[SoftwareVendorModel]) = {
    val requiredReadyFilters = filters.filterNot(_.eq(FullyReady)) ++ Seq(QuarterlyUpdates, TaxReturn)
    matchAvailableFilter(requiredReadyFilters)(vendors)
  }
  
  private[services] def matchFullyReadyOrToBeConfirmed(filters: Seq[VendorFilter])(vendors: Seq[SoftwareVendorModel]) = {
    val requiredReadyFilters = filters.filterNot(_.eq(FullyReady)) ++ Seq(QuarterlyUpdates, TaxReturn)
    matchAvailableOrToBeConfirmedFilter(requiredReadyFilters)(vendors)
  }

  private[services] def matchAvailableOrIntendedFilter(filters: Seq[VendorFilter])(vendors: Seq[SoftwareVendorModel]) = {
    vendors.filter(vendor => filters.forall { filter =>
      val status = vendor.getFeatureStatus(filter)
      status.isAvailable || status.isIntended
    })
  }

  private[services] def matchAvailableIntendedOrToBeConfirmedFilter(filters: Seq[VendorFilter])(vendors: Seq[SoftwareVendorModel]) = {
    vendors.filter(vendor => filters.forall { filter =>
      val status = vendor.getFeatureStatus(filter)
      status.isAvailableOrToBeConfirmed || status.isIntended
    })
  }
}
