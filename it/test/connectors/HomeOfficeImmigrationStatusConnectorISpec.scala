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

package connectors

import models.*
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.when
import support.BaseISpec
import repositories.SessionCacheRepository
import stubs.HomeOfficeImmigrationStatusStubs
import uk.gov.hmrc.http.*
import play.api.Application
import play.api.http.Status.*
import play.api.test.Helpers.{await, defaultAwaitTimeout}
import uk.gov.hmrc.mongoFeatureToggles.model.FeatureFlag

import java.time.{LocalDate, ZoneId}
import java.util.UUID
import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

class HomeOfficeImmigrationStatusConnectorISpec extends HomeOfficeImmigrationStatusConnectorISpecSetup {

  "HomeOfficeImmigrationStatusProxyConnector" when {

    "statusPublicFundsByMrz" must {

      "return status when mrz request successful" in {
        givenCheckByMrzSucceeds()
        when(mockFeatureFlagService.get(any())).thenReturn(Future(FeatureFlag(ServiceAvailableFlag, true)))
        val result = await(connector.statusPublicFundsByMrz(mrzRequest))

        val expectedResult = StatusCheckResult(
          fullName = "Jane Doe",
          dateOfBirth = LocalDate.parse("2001-01-31"),
          nationality = "IRL",
          statuses = List(
            ImmigrationStatus(
              productType = "EUS",
              immigrationStatus = "ILR",
              noRecourseToPublicFunds = true,
              statusEndDate = Some(LocalDate.parse("2018-01-31")),
              statusStartDate = LocalDate.parse("2018-12-12")
            )
          )
        )
        val expectedResponse =
          StatusCheckResponseWithStatus(OK, StatusCheckSuccessfulResponse(Some(correlationId), expectedResult))

        result mustBe expectedResponse
      }
    }

    "statusPublicFundsByNino" must {

      "return status when nino successful" in {
        givenCheckByNinoSucceeds()
        when(mockFeatureFlagService.get(any())).thenReturn(Future(FeatureFlag(ServiceAvailableFlag, true)))

        val result = await(connector.statusPublicFundsByNino(ninoRequest))

        val expectedResult = StatusCheckResult(
          fullName = "Jane Doe",
          dateOfBirth = LocalDate.parse("2001-01-31"),
          nationality = "IRL",
          statuses = List(
            ImmigrationStatus(
              productType = "EUS",
              immigrationStatus = "ILR",
              noRecourseToPublicFunds = true,
              statusEndDate = Some(LocalDate.parse("2018-01-31")),
              statusStartDate = LocalDate.parse("2018-12-12")
            )
          )
        )
        val expectedResponse =
          StatusCheckResponseWithStatus(OK, StatusCheckSuccessfulResponse(Some(correlationId), expectedResult))

        result mustBe expectedResponse
      }

      "return no body when 204" in {
        givenStatusWhenNoContent(correlationId)
        when(mockFeatureFlagService.get(any())).thenReturn(Future(FeatureFlag(ServiceAvailableFlag, true)))

        val result = await(connector.statusPublicFundsByNino(ninoRequest))

        val expectedResult = StatusCheckResponseWithStatus(
          NO_CONTENT,
          StatusCheckNoContentResponse(Some(correlationId))
        )

        result mustBe expectedResult
      }

      "return check error when 400 response ERR_REQUEST_INVALID" in {
        givenCheckByNinoErrorWhenMissingInputField()
        when(mockFeatureFlagService.get(any())).thenReturn(Future(FeatureFlag(ServiceAvailableFlag, true)))

        val result = await(connector.statusPublicFundsByNino(ninoRequest))

        val expectedResult = StatusCheckResponseWithStatus(
          BAD_REQUEST,
          StatusCheckErrorResponse(Some(correlationId), StatusCheckError("ERR_REQUEST_INVALID"))
        )

        result mustBe expectedResult
      }

      "return check error when 404 response ERR_NOT_FOUND" in {
        givenStatusCheckErrorWhenStatusNotFound()
        when(mockFeatureFlagService.get(any())).thenReturn(Future(FeatureFlag(ServiceAvailableFlag, true)))

        val result = await(connector.statusPublicFundsByNino(ninoRequest))

        val expectedResult = StatusCheckResponseWithStatus(
          NOT_FOUND,
          StatusCheckErrorResponse(Some(correlationId), StatusCheckError("ERR_NOT_FOUND"))
        )

        result mustBe expectedResult
      }

      "return check error when 400 response ERR_VALIDATION" in {
        givenStatusCheckErrorWhenDOBInvalid()
        when(mockFeatureFlagService.get(any())).thenReturn(Future(FeatureFlag(ServiceAvailableFlag, true)))

        val result = await(connector.statusPublicFundsByNino(ninoRequest))

        val expectedResult = StatusCheckResponseWithStatus(
          BAD_REQUEST,
          StatusCheckErrorResponse(
            Some(correlationId),
            StatusCheckError("ERR_VALIDATION", Option(Seq(FieldError("ERR_INVALID_DOB", "dateOfBirth"))))
          )
        )

        result mustBe expectedResult
      }

      "return check error if invalid JSON body return" in {
        givenStatusPublicFundsCheckStub("nino", CONFLICT, validByNinoRequestBody(), "", "some-correlation-id")
        when(mockFeatureFlagService.get(any())).thenReturn(Future(FeatureFlag(ServiceAvailableFlag, true)))

        val result = await(connector.statusPublicFundsByNino(ninoRequest))

        val expectedResult = StatusCheckResponseWithStatus(
          CONFLICT,
          StatusCheckErrorResponse(Some("some-correlation-id"), StatusCheckError("UNKNOWN_ERROR"))
        )

        result mustBe expectedResult
      }

      "throw exception if 5xx response" in {
        givenAnExternalServiceErrorCheckByNino()
        when(mockFeatureFlagService.get(any())).thenReturn(Future(FeatureFlag(ServiceAvailableFlag, true)))

        val result = await(connector.statusPublicFundsByNino(ninoRequest))

        val expectedResult = StatusCheckResponseWithStatus(
          INTERNAL_SERVER_ERROR,
          StatusCheckErrorResponse(Some("some-correlation-id"), StatusCheckError("UNKNOWN_ERROR"))
        )

        result mustBe expectedResult
      }
    }
  }

}

trait HomeOfficeImmigrationStatusConnectorISpecSetup extends BaseISpec with HomeOfficeImmigrationStatusStubs {

  private val HEADER_X_CORRELATION_ID = "X-Correlation-Id"
  private val correlationId           = UUID.randomUUID().toString
  given hc: HeaderCarrier =
    HeaderCarrier().withExtraHeaders(HEADER_X_CORRELATION_ID -> correlationId)

  val mockSessionCacheRepository: SessionCacheRepository = mock[SessionCacheRepository]

  override lazy val app: Application = appBuilder.build()

  lazy val connector: HomeOfficeImmigrationStatusProxyConnector =
    app.injector.instanceOf[HomeOfficeImmigrationStatusProxyConnector]

  val firstName      = "Doe"
  val lastName       = "Jane"
  val dobStr         = "2001-01-31"
  val dob: LocalDate = LocalDate.parse(dobStr)

  val ninoRequest: NinoSearch = NinoSearch(
    nino,
    firstName,
    lastName,
    dobStr,
    StatusCheckRange(
      Some(LocalDate.now(ZoneId.of("UTC")).minusMonths(queryMonths)),
      Some(LocalDate.now(ZoneId.of("UTC")))
    )
  )

  val mrzRequest: MrzSearch = MrzSearch(
    "PASSPORT",
    "123456789",
    dob,
    "AFG",
    StatusCheckRange(
      Some(LocalDate.now(ZoneId.of("UTC")).minusMonths(queryMonths)),
      Some(LocalDate.now(ZoneId.of("UTC")))
    )
  )
}
