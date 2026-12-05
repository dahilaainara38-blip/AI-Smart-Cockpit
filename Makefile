.PHONY: doctor up down status eval eval-memory-30 eval-a1 eval-a2 eval-a3 package

BASE_URL ?= http://127.0.0.1:8080
EVAL_CASES ?= eval/cases/smoke.json

doctor:
	@bash scripts/doctor.sh

up:
	@bash scripts/dev_up.sh

down:
	@bash scripts/dev_down.sh

status:
	@curl --fail --silent --show-error "$(BASE_URL)/api/v1/health"
	@printf '\n'

eval:
	@curl --fail --silent --show-error "$(BASE_URL)/api/v1/health" >/dev/null
	@python3 eval/scripts/eval_runner.py \
		--base-url "$(BASE_URL)" \
		--cases "$(EVAL_CASES)"

eval-memory-30:
	@curl --fail --silent --show-error "$(BASE_URL)/api/v1/health" >/dev/null
	@python3 eval/scripts/eval_runner.py \
		--base-url "$(BASE_URL)" \
		--cases "eval/cases/memory-30.json"

eval-a2:
	@curl --fail --silent --show-error "$(BASE_URL)/api/v1/health" >/dev/null
	@python3 eval/scripts/capability_audit.py \
		--base-url "$(BASE_URL)" \
		--cases "eval/cases/tool-stability-50.json" \
		--output "artifacts/capability/a2-tool-stability"

eval-a1:
	@curl --fail --silent --show-error "$(BASE_URL)/api/v1/health" >/dev/null
	@python3 eval/scripts/capability_audit.py \
		--base-url "$(BASE_URL)" \
		--cases "eval/cases/memory-references-10.json" \
		--output "artifacts/capability/a1-memory-references"

eval-a3:
	@curl --fail --silent --show-error "$(BASE_URL)/api/v1/health" >/dev/null
	@python3 eval/scripts/capability_audit.py \
		--base-url "$(BASE_URL)" \
		--cases "eval/cases/a3-fast.json" \
		--output "artifacts/capability/a3-fast"

package:
	@./mvnw -q test
	@npm --prefix frontend run build
	@bash scripts/package_submission.sh
