package app.updriver.data

/*
 * Raiz de composição. O banco e o journal são injetados à mão em cada agregado — sem Hilt,
 * sem Koin, o grafo inteiro cabe nestas linhas.
 *
 * turnos (shifts) ..... jornada, rota GPS e viagens
 * custos (costs) ...... despesas, manutenção e o rateio que alimenta o balanço
 * ofertas (offers) .... leituras da tela do app de transporte, só no aparelho
 * veículos (vehicles) . frota e a divisão do custo fixo entre motoristas
 * conta (users) ....... cadastro e login
 * sync / desfazer ..... journal, pareamento e histórico
 * demo / backup ....... cenário de exemplo e o JSON exportável
 */
class Repo(db: AppDatabase, device: String = "") {

    internal val journal = SyncJournal(db, device)

    val shifts = ShiftStore(db, journal)
    val costs = CostStore(db, journal, shifts)
    val offers = OfferStore(db)
    val vehicles = VehicleStore(db, journal)
    val users = UserStore(db, journal)
    val sync = SyncStore(db, device, journal, shifts)
    val undo = UndoStore(db, journal, shifts)
    val demo = DemoStore(db, journal)
    val backup = BackupStore(db, journal)

    // Conta que está dirigindo agora: o journal carrega o gid dela em cada mudança.
    var actorGid: String
        get() = journal.actorGid
        set(value) { journal.actorGid = value }
}
