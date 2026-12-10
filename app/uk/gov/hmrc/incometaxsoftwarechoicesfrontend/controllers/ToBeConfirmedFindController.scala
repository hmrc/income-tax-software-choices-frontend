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
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.services.SoftwareChoicesService
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.views.html.ToBeConfirmedFindView

import javax.inject.{Inject, Singleton}

@Singleton
class ToBeConfirmedFindController @Inject()(view: ToBeConfirmedFindView,
                                            identify: SessionIdentifierAction,
                                            requireData: RequireUserDataRefiner,
                                            softwareChoicesService: SoftwareChoicesService)
                                           (implicit mcc: MessagesControllerComponents, appConfig: AppConfig) extends BaseFrontendController {

  def show(): Action[AnyContent] = (identify andThen requireData) { implicit request =>
    given Request[AnyContent] = request

    request.userFilters.finalFilters match {
      case filters if filters.nonEmpty =>
        val itemsToBeConfirmed = softwareChoicesService.getToBeConfirmedFilterKeys(filters)

        Ok(view(
          userTypeString = getUserTypeAsString(request.userType),
          backLink = routes.CheckYourAnswersController.show().url,
          itemsToBeConfirmed = itemsToBeConfirmed,
          softwareResultsUrl = routes.SearchSoftwareController.show(),
        ))
      case _ =>
        throw new SCInconsistentDataException("[ToBeConfirmedFindController][show] - Could not find valid user answers")
    }

  }
  
}