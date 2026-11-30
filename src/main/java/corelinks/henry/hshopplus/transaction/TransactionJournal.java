package corelinks.henry.hshopplus.transaction;

import corelinks.henry.hshopplus.storage.Database;
import corelinks.henry.hshopplus.storage.TransactionRepository;
import java.util.UUID;

public final class TransactionJournal {

    private final Database database;
    private final TransactionRepository repository;

    public TransactionJournal(Database database, TransactionRepository repository) {
        this.database = database;
        this.repository = repository;
    }

    public void begin(TransactionRecord record) {
        database.writeLogged("begin transaction " + record.id(), connection -> {
            repository.insert(connection, record, TransactionStatus.PENDING);
            return null;
        });
    }

    public void commit(UUID id) {
        update(id, TransactionStatus.COMMITTED);
    }

    public void rollback(UUID id) {
        update(id, TransactionStatus.ROLLED_BACK);
    }

    public void recordCompleted(TransactionRecord record) {
        database.writeLogged("record transaction " + record.id(), connection -> {
            repository.insert(connection, record, TransactionStatus.COMMITTED);
            return null;
        });
    }

    private void update(UUID id, TransactionStatus status) {
        database.writeLogged("update transaction " + id, connection -> {
            repository.updateStatus(connection, id, status);
            return null;
        });
    }
}
