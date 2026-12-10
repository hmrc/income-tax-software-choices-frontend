/*
 * Copyright 2025 HM Revenue & Customs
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

import play.api.libs.json.{Reads, __}

sealed trait FeatureStatus {
  val key: String

  def isAvailable: Boolean = this == FeatureStatus.Available

  def isAvailableOrToBeConfirmed: Boolean = isAvailable || this == FeatureStatus.ToBeConfirmed
  
  def isToBeConfirmed: Boolean = this == FeatureStatus.ToBeConfirmed
  
  def isIntended: Boolean = this == FeatureStatus.Intended
  
  def isNotApplicable: Boolean = this == FeatureStatus.NotApplicable
}

object FeatureStatus {
  case object Available extends FeatureStatus {
    override val key: String = "Available"
  }

  case object Intended extends FeatureStatus {
    override val key: String = "Intended"
  }

  case object ToBeConfirmed extends FeatureStatus {
    override val key: String = "TBC"
  }

  case object NotApplicable extends FeatureStatus {
    override val key: String = "N/A"
  }

  implicit val reads: Reads[FeatureStatus] = __.read[String] map {
    case "Available" => Available
    case "Intended" => Intended
    case "TBC" => ToBeConfirmed
    case "N/A" => NotApplicable
  }

}
