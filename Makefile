.PHONY: eval

BASE_URL ?= http://127.0.0.1:8080
EVAL_CASES ?= eval/cases/smoke.json

eval:
	@curl --fail --silent --show-error "$(BASE_URL)/api/v1/health" >/dev/null
	@python3 eval/scripts/eval_runner.py \
		--base-url "$(BASE_URL)" \
		--cases "$(EVAL_CASES)"
