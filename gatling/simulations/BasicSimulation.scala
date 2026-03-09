package simulations

import io.gatling.core.Predef._
import io.gatling.http.Predef._
import scala.concurrent.duration._

class BasicSimulation extends Simulation {

  // ──────────────────────────────────────────────
  // Configure your target here
  // ──────────────────────────────────────────────
  val httpProtocol = http
    .baseUrl("http://target-service:8080")  // Change to your service URL
    .acceptHeader("application/json")
    .acceptEncodingHeader("gzip, deflate")
    .userAgentHeader("Gatling/LoadTest")

  // ──────────────────────────────────────────────
  // Scenarios
  // ──────────────────────────────────────────────
  val healthCheck = scenario("Health Check")
    .exec(
      http("GET /health")
        .get("/health")
        .check(status.is(200))
    )

  val browseApi = scenario("Browse API")
    .exec(
      http("GET /")
        .get("/")
        .check(status.is(200))
    )
    .pause(1, 3)
    .exec(
      http("GET /api/items")
        .get("/api/items")
        .check(status.in(200, 304))
    )
    .pause(500.milliseconds, 2.seconds)

  // ──────────────────────────────────────────────
  // Load profile
  // ──────────────────────────────────────────────
  setUp(
    healthCheck.inject(
      atOnceUsers(1)
    ),
    browseApi.inject(
      nothingFor(5.seconds),
      rampUsersPerSec(1).to(10).during(30.seconds),
      constantUsersPerSec(10).during(60.seconds),
      rampUsersPerSec(10).to(1).during(15.seconds)
    )
  ).protocols(httpProtocol)
    .assertions(
      global.responseTime.max.lt(5000),
      global.responseTime.mean.lt(1000),
      global.successfulRequests.percent.gt(95.0)
    )
}
