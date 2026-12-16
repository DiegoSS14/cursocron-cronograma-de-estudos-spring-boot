DROP TRIGGER IF EXISTS trg_prevent_execution_log_mutation ON study_execution_logs;

CREATE TRIGGER trg_prevent_execution_log_mutation
    BEFORE UPDATE ON study_execution_logs
    FOR EACH ROW
    EXECUTE FUNCTION prevent_execution_log_mutation();
