package app.updriver.data

import kotlinx.coroutines.flow.Flow

/*
 * Agregado da conta: cadastro, login e preferências do motorista. As três telas que mexem em
 * usuário passam por aqui; a senha em si quem deriva é o Auth, fora da thread de interface.
 */
class UserStore internal constructor(private val db: AppDatabase, private val journal: SyncJournal) {

    fun userFlow(id: Long): Flow<User?> = db.users().flow(id)

    suspend fun userById(id: Long): User? = db.users().byId(id)
    suspend fun userByEmail(email: String): User? = db.users().byEmail(email.trim())
    suspend fun userByGid(gid: String): User? = db.users().byGid(gid)

    suspend fun createUser(name: String, email: String, city: String, phone: String, password: String): User? {
        val normalized = email.trim().lowercase()
        if (db.users().byEmail(normalized) != null) return null
        val salt = Auth.newSalt()
        val u = User(
            name = name.trim(), email = normalized, phone = phone.trim(), city = city.trim(),
            passHash = Auth.hashAsync(password, salt), salt = salt
        )
        val id = db.users().insert(u.copy(gid = u.gid.ifEmpty { journal.newGid() }))
        journal.record("users", id, "upsert")
        return u.copy(id = id)
    }

    suspend fun authenticate(email: String, password: String): User? {
        val u = db.users().byEmail(email.trim()) ?: return null
        if (!Auth.verifyAsync(password, u.salt, u.passHash)) return null
        if (Auth.isLegacy(u.passHash)) {
            val salt = Auth.newSalt()
            val upgraded = u.copy(salt = salt, passHash = Auth.hashAsync(password, salt))
            db.users().update(upgraded)
            journal.record("users", upgraded.id, "upsert")
            return upgraded
        }
        return u
    }

    suspend fun updateUser(u: User) {
        db.users().update(u)
        journal.record("users", u.id, "upsert")
    }
}
