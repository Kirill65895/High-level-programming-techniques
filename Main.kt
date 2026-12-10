import kotlinx.cli.ArgParser
import kotlinx.cli.ArgType
import java.security.MessageDigest
import kotlin.system.exitProcess

/** Коды ответа программы. */
object Code {
    const val OK = 0
    const val HELP = 1
    const val WRONG_PASSWORD = 2
    const val WRONG_LOGIN = 3
    const val UNKNOWN_ACTION = 4
    const val NO_ACCESS = 5
    const val NO_RESOURCE = 6
    const val BAD_FORMAT = 7
    const val VOLUME_EXCEEDED = 8
}

enum class Action(val flag: String) {
    READ("read"), WRITE("write"), EXECUTE("execute");

    companion object {
        fun parse(s: String): Action? = values().firstOrNull { it.flag == s }
    }
}

class User(val salt: String, val hash: String)

// ---------- Данные (хранятся в коде) ----------

/** Пароли хранятся только в виде SHA-256(соль + пароль). */
val users: Map<String, User> = mapOf(
    "alice" to User("s4lt_alice", "e723c99012295153f1d2fc5f95e22a674900f0ce4c9f288253e4bcbcb7fe9c9a"), // пароль: qwerty
    "bob" to User("b0b_s4lt", "7ec1d3b142fdc59c5821a0215bf24d75242e8f5b7820776802d9c3ff0566eca9")        // пароль: 12345
)

/** Иерархия ресурсов: полный путь -> максимальный объем. */
val resources: Map<String, Int> = mapOf(
    "A" to 100,
    "A.B" to 50,
    "A.B.C" to 20,
    "A.D" to 80,
    "X" to 10,
    "X.Y" to 5
)

/** Права: пользователь -> путь ресурса -> набор действий. Наследуются потомками. */
val permissions: Map<String, Map<String, Set<Action>>> = mapOf(
    "alice" to mapOf(
        "A" to setOf(Action.READ, Action.WRITE),
        "A.B.C" to setOf(Action.EXECUTE),
        "X" to setOf(Action.READ)
    ),
    "bob" to mapOf(
        "A.D" to setOf(Action.READ),
        "X.Y" to setOf(Action.READ, Action.WRITE, Action.EXECUTE)
    )
)

// ---------- Логика ----------

val RESOURCE_REGEX = Regex("^[A-Za-z0-9_]{1,20}(\\.[A-Za-z0-9_]{1,20})*$")

val HELP_TEXT = """
Использование: java -jar app.jar --login <логин> --password <пароль> --action <действие> --resource <путь> --volume <объем>

Аргументы:
  -l, --login     <строка>  Логин пользователя
  -p, --password  <строка>  Пароль пользователя
  -a, --action    <строка>  Действие: read, write или execute
  -r, --resource  <строка>  Путь до ресурса, например A.B.C
                            (имена до 20 символов: a-z, A-Z, 0-9, _; разделитель - точка)
  -v, --volume    <число>   Объем запрашиваемого ресурса (целое неотрицательное число)
  -h, --help                Показать эту справку

Коды ответа:
  0 Успешное выполнение          5 Нет доступа
  1 Запрошена справка            6 Несуществующий ресурс
  2 Неверный пароль              7 Некорректный формат ресурса или объема
  3 Неверный логин               8 Превышение максимального объема
  4 Неизвестное действие
""".trimIndent()

fun hashPassword(password: String, salt: String): String {
    val md = MessageDigest.getInstance("SHA-256")
    md.update(salt.toByteArray(Charsets.UTF_8))
    md.update(password.toByteArray(Charsets.UTF_8))
    return md.digest().joinToString("") { "%02x".format(it) }
}

fun hasAccess(login: String, resource: String, action: Action): Boolean {
    val userPerms = permissions[login] ?: return false
    val parts = resource.split(".")
    // проверяем сам ресурс и всех его предков (права наследуются)
    for (i in 1..parts.size) {
        val path = parts.take(i).joinToString(".")
        if (userPerms[path]?.contains(action) == true) return true
    }
    return false
}

fun help(): Int {
    println(HELP_TEXT)
    return Code.HELP
}

fun run(args: Array<String>): Int {
    if (args.any { it == "-h" || it == "--help" }) return help()

    val parser = ArgParser("app")
    val login by parser.option(ArgType.String, "login", "l", "Логин")
    val password by parser.option(ArgType.String, "password", "p", "Пароль")
    val action by parser.option(ArgType.String, "action", "a", "Действие")
    val resource by parser.option(ArgType.String, "resource", "r", "Путь до ресурса")
    val volume by parser.option(ArgType.String, "volume", "v", "Объем")

    try {
        parser.parse(args)
    } catch (e: Throwable) {
        return help()
    }

    val loginV = login ?: return help()
    val passwordV = password ?: return help()
    val actionV = action ?: return help()
    val resourceV = resource ?: return help()
    val volumeV = volume ?: return help()

    val user = users[loginV] ?: return Code.WRONG_LOGIN

    val actual = hashPassword(passwordV, user.salt).toByteArray()
    if (!MessageDigest.isEqual(actual, user.hash.toByteArray())) return Code.WRONG_PASSWORD

    val act = Action.parse(actionV) ?: return Code.UNKNOWN_ACTION

    if (!RESOURCE_REGEX.matches(resourceV)) return Code.BAD_FORMAT
    val vol = volumeV.toIntOrNull()
    if (vol == null || vol < 0) return Code.BAD_FORMAT

    val max = resources[resourceV] ?: return Code.NO_RESOURCE

    if (!hasAccess(loginV, resourceV, act)) return Code.NO_ACCESS

    if (vol > max) return Code.VOLUME_EXCEEDED

    return Code.OK
}

fun main(args: Array<String>) {
    exitProcess(run(args))
}
