package vn.tnt.gym.core.program

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.tnt.gym.core.database.GymRepository
import vn.tnt.gym.core.model.Program
import javax.inject.Inject

class ProgramFiles @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: GymRepository
) {
    suspend fun preview(uri: Uri): ProgramFile = withContext(Dispatchers.IO) {
        checkNotNull(context.contentResolver.openInputStream(uri)) { "Không đọc được tệp giáo án." }.use {
            ProgramFormat.read(ProgramFormat.bounded(it))
        }
    }

    suspend fun export(uri: Uri, program: Program) = withContext(Dispatchers.IO) {
        val file = ProgramFormat.toFile(program, repository.dao.allExercises())
        val bytes = ProgramFormat.write(file)
        checkNotNull(context.contentResolver.openOutputStream(uri, "wt")) { "Không mở được tệp giáo án đích." }.use {
            it.write(bytes)
        }
    }
}
