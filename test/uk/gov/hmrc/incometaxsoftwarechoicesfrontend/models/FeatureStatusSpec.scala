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

package uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models

import org.scalatestplus.play.PlaySpec
import play.api.libs.json.{JsString, JsSuccess}
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.models.FeatureStatus.*

class FeatureStatusSpec extends PlaySpec {

  "FeatureStatus" should {
    "read each supported status from JSON" in {
      Seq(Available, Intended, ToBeConfirmed, NotApplicable).foreach { status =>
        JsString(status.key).validate[FeatureStatus] mustBe JsSuccess(status)
      }
    }

    "recognise only confirmed availability as available" in {
      Available.isAvailable mustBe true
      ToBeConfirmed.isAvailable mustBe false
      Intended.isAvailable mustBe false
      NotApplicable.isAvailable mustBe false
    }

    "recognise available and to be confirmed for filtering" in {
      Available.isAvailableOrToBeConfirmed mustBe true
      ToBeConfirmed.isAvailableOrToBeConfirmed mustBe true
      Intended.isAvailableOrToBeConfirmed mustBe false
      NotApplicable.isAvailableOrToBeConfirmed mustBe false
    }
  }

}
