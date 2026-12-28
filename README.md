# Spring Boot in a Lambda container POC

[![CI](https://github.com/jwatts21/spring-boot-lambda-container/actions/workflows/ci.yml/badge.svg)](https://github.com/jwatts21/spring-boot-lambda-container/actions/workflows/ci.yml)

**[Interactive design page](https://jeromewatts.com/spring-boot-lambda-container/)**

This POC answers one question: can a Java web server run as a container in Lambda? Yes. The app is an
ordinary Spring Boot loan application API. Its Java code contains nothing about AWS.

Status: deployed to AWS on 2026-12-26 and tested there. The destroy command is not tested.

| First request to a new copy | Start the copy | Answer | Total in Lambda |
|-----------------------------|----------------|--------|-----------------|
| Without SnapStart | 7.29 s | 0.45 s | 7.74 s |
| With SnapStart | 0.46 s | 0.41 s | 0.88 s |

The next requests to the same copy took about 6 ms in Lambda. These numbers are from one measurement of each type.

## How it works

Lambda sends *events* (JSON messages). Spring Boot expects *web requests*. The AWS Lambda Web Adapter
is a small program in the image that translates between them.

```
              ┌──────────────── one Lambda copy ────────────────┐
web request ─▶│ Lambda event ─▶ adapter ─▶ web request ─▶ Spring │
              │                                          Boot   │
              └─────────────────────────────────────────────────┘
```

One line in the `Dockerfile` adds the adapter. Lambda starts it. Other hosts, such as ECS Fargate or your
computer, ignore it, so the same image runs there with no change.

## Design decisions

| Decision | Reason | Tradeoff |
|----------|--------|----------|
| Put the adapter in the image, and keep AWS code out of the Java code | The same image runs on Lambda and as an ordinary web server | Each Lambda copy handles one request at a time |
| Use SnapStart | Java and Spring Boot took 7.29 s to start | It can cost money for a custom image |
| Use a Function URL with `AWS_IAM` | The POC must not be open to the internet | Each caller must sign the request |

## The API

`POST /loan-applications` calculates the monthly payment at a fixed 8% yearly rate. It then compares all monthly debt,
including the new payment, with monthly income. The rate and the limits are invented.

| Debt share of income | Decision |
|----------------------|----------|
| 36% or less | `APPROVED` |
| More than 36%, up to 43% | `MANUAL_REVIEW` |
| More than 43% | `DECLINED` |

The rule is in `src/main/java/poc/loans/LoanPolicy.java`. Change `decide()` to try your own policy.

## Use on your computer

You need Docker. Run it as an ordinary web server:

```bash
./stack.sh run
```

Then, in a second terminal:

```bash
curl -H 'content-type: application/json' -d '{"amount": 10000, "termMonths": 12, "monthlyIncome": 6000, "monthlyDebt": 500}' http://localhost:8080/loan-applications
```

Run the same image the way Lambda does. This sends the Lambda event in `events/apply.json` through the adapter:

```bash
./stack.sh lambda-local
```

Run only the tests:

```bash
mvn test
```

CI builds the image, which runs the unit tests, and then sends the sample event through the Lambda emulator.

## Use on AWS

`./stack.sh deploy` builds the image, pushes it to a private image store (ECR), and creates the function in the
account that `AWS_PROFILE` names. `./stack.sh call` sends one signed application and prints the time it took.

```bash
export AWS_PROFILE=my-profile
./stack.sh deploy
./stack.sh call
```

The web address accepts only requests signed with credentials from the AWS account. It is not open to the internet.

`./stack.sh destroy` removes everything, including the images. Do this when you finish, because SnapStart can cost
money while the function exists. AWS makes it free for its *managed* Java runtimes, and this is a custom image.
At the published price, 2 GB is about $8 a month for each deployed version, and each deploy adds a version.

## Things to learn from it

- **One request for each copy.** By default a Lambda copy handles one request at a time. Ten requests at the same
  time need ten copies, each with its own Spring Boot.
- **Memory is not shared.** `requestsServedByThisCopy` in the answer counts only the requests to that copy. This is
  why real loan data must go in a database. This demo stores nothing.
- **Cold start.** The first request to a new copy waits for Java to start. SnapStart saves a picture of the started
  app and copies it, so a new copy does not start from zero.

## Settings to know

| Setting | Value | Reason |
|---------|-------|--------|
| Reserved copies | 10 | This sets 10 copies aside for the function and is also the maximum. |
| Memory | 2048 MB | Lambda gives more CPU with more memory, so Java starts faster. |
| SnapStart | On, for the `live` version | It works only on published versions. |
| Address access | `AWS_IAM` | Only signed requests from the account. |

SnapStart copies everything in memory. If you add code that creates random IDs or opens database connections at
startup, read [Handling uniqueness](https://docs.aws.amazon.com/lambda/latest/dg/snapstart-uniqueness.html) first.

Sources: [Lambda Web Adapter](https://aws.github.io/aws-lambda-web-adapter),
[SnapStart for container images](https://docs.aws.amazon.com/lambda/latest/dg/snapstart-runtime-hooks-custom.html),
[Lambda pricing](https://aws.amazon.com/lambda/pricing/)

## License

[MIT](LICENSE)
