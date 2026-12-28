#!/bin/sh
# Usage: ./stack.sh run | lambda-local
#        AWS_PROFILE=<profile> ./stack.sh deploy | call | destroy
set -eu
cd "$(dirname "$0")"
export AWS_REGION="${AWS_REGION:-us-east-1}" AWS_PAGER=""
STACK=spring-boot-lambda-container-poc
APPLICATION='{"amount": 10000, "termMonths": 12, "monthlyIncome": 6000, "monthlyDebt": 500}'

output() {
  aws cloudformation describe-stacks --stack-name "$STACK" \
    --query "Stacks[0].Outputs[?OutputKey=='$1'].OutputValue" --output text
}

# No default account: a deploy or destroy must name its target.
case "${1:-}" in
  deploy | call | destroy) export AWS_PROFILE="${AWS_PROFILE:?Set AWS_PROFILE to the target account profile}" ;;
esac

case "${1:-}" in
  run) # an ordinary web server on this computer
    docker build -t "$STACK" .
    docker run --rm -p 127.0.0.1:8080:8080 "$STACK"
    ;;
  lambda-local) # the same image behind AWS's Lambda emulator; sends one event, then stops
    docker build -t "$STACK:lambda-local" --target lambda-local .
    CONTAINER=$(docker run -d --rm -p 127.0.0.1::8080 -e AWS_LWA_PORT=8081 -e SERVER_PORT=8081 "$STACK:lambda-local")
    trap 'docker stop "$CONTAINER" >/dev/null' EXIT
    ADDRESS=$(docker port "$CONTAINER" 8080)
    curl -sS --fail --retry 10 --retry-all-errors --retry-delay 1 --data @events/apply.json \
      "http://$ADDRESS/2015-03-31/functions/function/invocations"
    echo
    ;;
  deploy)
    REGISTRY="$(aws sts get-caller-identity --query Account --output text).dkr.ecr.$AWS_REGION.amazonaws.com"
    IMAGE="$REGISTRY/$STACK:$(date +%Y%m%d%H%M%S)" # a new tag each time, so Lambda publishes a new version
    aws ecr describe-repositories --repository-names "$STACK" >/dev/null 2>&1 ||
      aws ecr create-repository --repository-name "$STACK" >/dev/null
    aws ecr get-login-password | docker login --username AWS --password-stdin "$REGISTRY"
    # Lambda does not accept the extra provenance record that Docker adds by default.
    docker build --platform linux/arm64 --provenance=false -t "$IMAGE" .
    docker push "$IMAGE"
    aws cloudformation deploy --stack-name "$STACK" --template-file template.yaml \
      --parameter-overrides "ImageUri=$IMAGE" --capabilities CAPABILITY_IAM CAPABILITY_AUTO_EXPAND
    echo "Address (signed requests only): $(output LoanUrl)"
    ;;
  call) # sends one signed application to AWS
    URL=$(output LoanUrl)
    CREDENTIALS=$(aws configure export-credentials --format env)
    eval "$CREDENTIALS"
    # curl reads the keys from standard input, so they do not show in the process list.
    printf 'user = "%s:%s"\nheader = "x-amz-security-token: %s"\n' \
      "$AWS_ACCESS_KEY_ID" "$AWS_SECRET_ACCESS_KEY" "$AWS_SESSION_TOKEN" |
      curl -sS -K - --aws-sigv4 "aws:amz:$AWS_REGION:lambda" -H 'content-type: application/json' \
        -d "$APPLICATION" -w '\nHTTP %{http_code} in %{time_total} s\n' "${URL}loan-applications"
    ;;
  destroy)
    aws cloudformation delete-stack --stack-name "$STACK"
    aws cloudformation wait stack-delete-complete --stack-name "$STACK"
    aws ecr delete-repository --repository-name "$STACK" --force >/dev/null
    ;;
  *)
    echo "Usage: $0 run | lambda-local | deploy | call | destroy" >&2
    exit 1
    ;;
esac
