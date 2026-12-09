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

import play.api.mvc.{Action, AnyContent, MessagesControllerComponents, Request}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.config.{AppConfig, SCInconsistentDataException}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.controllers.actions.{RequireUserDataRefiner, SessionIdentifierAction}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.SoftwareType.Recognised
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.SoftwareVendorModel
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.services.SoftwareChoicesService
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.views.html.ToBeConfirmedCheckView

import javax.inject.{Inject, Singleton}

@Singleton
class ToBeConfirmedCheckController @Inject()(view: ToBeConfirmedCheckView,
                                             identify: SessionIdentifierAction,
                                             requireData: RequireUserDataRefiner,
                                             softwareChoicesService: SoftwareChoicesService)
                                            (implicit mcc: MessagesControllerComponents, appConfig: AppConfig) extends BaseFrontendController {

  def show(): Action[AnyContent] = (identify andThen requireData) { implicit request =>
    given Request[AnyContent] = request

    val itemsToBeConfirmed = softwareChoicesService.getToBeConfirmedFilterKeys(request.userFilters.finalFilters)

    request.product match {
      case Some(product) if product.softwareType == Recognised =>
        Ok(view(
          productName = product.name,
          itemsToBeConfirmed = itemsToBeConfirmed,
          backLink = routes.CheckYourAnswersController.show().url,
          productWebsite = getProductWebsite(product.productId),
          userType = request.userType
        ))
      case _ => throw new SCInconsistentDataException("[ToBeConfirmedCheckController][show] - Could not find details for valid product in answers")
    }

  }

  private def getProductWebsite(productId: Int): String = {
    softwareChoicesService.getSoftwareVendor(productId) match {
      case Some(model) => model.website
      case None => throw new SCInconsistentDataException("[ToBeConfirmedCheckController][show] - Could not find details of product with matching productId in software vendor list")
    }
  }
}