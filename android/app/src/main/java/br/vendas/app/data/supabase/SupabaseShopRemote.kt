package br.vendas.app.data.supabase

import br.vendas.app.data.ShopRemote
import br.vendas.app.data.ShopSettings
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ShopDto(
    @SerialName("owner_id") val ownerId: String,
    val name: String,
    val phone: String? = null,
)

/** The seller's row in public.shops; row level security returns only hers. */
class SupabaseShopRemote(private val client: SupabaseClient) : ShopRemote {

    override suspend fun load(): ShopSettings? =
        client.postgrest["shops"]
            .select(Columns.list("owner_id", "name", "phone"))
            .decodeSingleOrNull<ShopDto>()
            ?.let { ShopSettings(name = it.name, phone = it.phone.orEmpty()) }

    override suspend fun save(settings: ShopSettings) {
        val owner = checkNotNull(client.auth.currentUserOrNull()?.id) { "Not signed in" }
        client.postgrest["shops"].upsert(
            ShopDto(ownerId = owner, name = settings.name, phone = settings.phone.ifBlank { null }),
        ) {
            onConflict = "owner_id"
        }
    }
}
