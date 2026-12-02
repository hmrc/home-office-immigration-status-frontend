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

package endpoints

import models.ServiceAvailableFlag
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.when
import play.api.http.Status.SERVICE_UNAVAILABLE
import play.api.libs.ws.WSResponse
import play.api.test.Helpers.{await, defaultAwaitTimeout}
import support.ISpec
import play.api.libs.ws.DefaultBodyReadables.readableAsString
import play.api.libs.ws.WSBodyWritables.writeableOf_urlEncodedSimpleForm
import scala.concurrent.ExecutionContext.Implicits.global
import uk.gov.hmrc.mongoFeatureToggles.model.FeatureFlag

import scala.concurrent.Future

class ShutteredISpec extends ISpec {

  val get: String => Future[WSResponse]  = request(_).get()
  val post: String => Future[WSResponse] = request(_).post(Map.empty[String, String])

  "an endpoint" when {
    Seq[(String, String => Future[WSResponse])](
      "/"                   -> get,
      "/search-by-nino"     -> get,
      "/search-by-nino"     -> post,
      "/search-by-passport" -> get,
      "/search-by-passport" -> post,
      "/status-result"      -> get,
      "/foo"                -> get
    ).foreach { case (path, request) =>
      s"path is $path and method is ${request.getClass.getName} and app is shuttered" must {
        "return the shutter page" in {
          when(mockFeatureFlagService.get(any())).thenReturn(Future(FeatureFlag(ServiceAvailableFlag, false)))
          val result: WSResponse = await(request(path))

          result.status mustBe SERVICE_UNAVAILABLE
          result.body must include(htmlEscapedMessage("shuttering.title"))
        }
      }
    }
  }

}
