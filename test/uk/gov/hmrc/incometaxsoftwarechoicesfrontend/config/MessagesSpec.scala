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

package uk.gov.hmrc.incometaxsoftwarechoicesfrontend.config

import org.scalatestplus.play.PlaySpec
import uk.gov.hmrc.incometaxsoftwarechoicesfrontend.helpers.MessagesMatcher

import scala.io.Source

class MessagesSpec extends PlaySpec with MessagesMatcher {
  override val excludedKeys: Set[String] = Set(
    "product-details.explanation-link.text",
    "product-details.explanation-link.link"
  )

  private val messageKeysEnglish: List[String] = getMessageKeys("messages").toList
  private lazy val messageKeySetEnglish = messageKeysEnglish.toSet

  private val messageKeysWelsh: List[String] = getMessageKeys("messages.cy").toList
  private lazy val messageKeySetWelsh = messageKeysWelsh.toSet

  "Messages present in Welsh (conf/messages.cy)" should {
    "also have an English translation (conf/messages)" in {
      messageKeySetWelsh must allBeIn(messageKeySetEnglish)
    }

    "not contain duplicate keys" in {
      messageKeysWelsh must containUniqueKeys
    }

    "contain only permitted characters" in {
      messageKeysWelsh must containOnlyPermittedCharacters
    }
  }

  "Messages present in English (conf/messages)" should {
    "also have a Welsh translation (conf/messages.cy)" in {
      messageKeySetEnglish must allBeIn(messageKeySetWelsh)
    }

    "not contain duplicate keys" in {
      messageKeysEnglish must containUniqueKeys
    }

    "contain only permitted characters" in {
      messageKeysEnglish must containOnlyPermittedCharacters
    }
  }

  "Check your answers message keys" should {
    "have English and Welsh translations for all selected answer labels" in {
      getMessageValue("messages", "additional-income-source.trusts-or-estates") mustBe "Trusts or estates income"
      getMessageValue("messages.cy", "additional-income-source.trusts-or-estates") mustBe "Incwm o ystadau neu ymddiriedolaethau"
      getMessageValue("messages", "other-items.residence-and-fig-regime") mustBe "Residence and foreign income and gains (FIG) regime"
      getMessageValue("messages.cy", "other-items.residence-and-fig-regime") mustBe "Preswylfa a chyfundrefn incwm ac enillion tramor (FIG)"
    }
  }

  private def getMessageKeys(fileName: String) = {
    Source.fromResource(fileName)
      .getLines()
      .map(_.trim)
      .filter(!_.startsWith("#"))
      .filter(_.nonEmpty)
      .map(_.split(' ').head)
  }

  private def getMessageValue(fileName: String, key: String): String = {
    Source.fromResource(fileName)
      .getLines()
      .map(_.trim)
      .find(_.takeWhile(_ != '=').trim == key)
      .map(_.split("=", 2)(1).trim)
      .getOrElse(fail(s"Message key '$key' not found in $fileName"))
  }
}
