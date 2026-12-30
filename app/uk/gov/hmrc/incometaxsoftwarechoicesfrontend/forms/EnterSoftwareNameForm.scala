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

package uk.gov.hmrc.incometaxsoftwarechoicesfrontend.forms

import play.api.data.{Form, FormError}
import play.api.data.Forms.*
import play.api.data.format.{Formats, Formatter}

object EnterSoftwareNameForm {
  val formKey: String = "enter-software-name"
  val formEmptyErrorKey: String = "enter-software-name.error.empty"

  private val productIdFormatter: Formatter[Int] = new Formatter[Int] {
    override def bind(key: String, data: Map[String, String]): Either[Seq[FormError], Int] =
      Formats.intFormat.bind(key, data) match {
        case Right(productId) => Right(productId)
        case Left(_) => Left(Seq(FormError(key, formEmptyErrorKey)))
      }

    override def unbind(key: String, value: Int): Map[String, String] =
      Formats.intFormat.unbind(key, value)
  }

  val form: Form[Int] = Form[Int](
    single(
      formKey -> of[Int](productIdFormatter)
    )
  )
}
