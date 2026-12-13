package io.bivr.core.chain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class GnoKeyTest {

    @Test
    fun `address and public key of the private key 1`() {
        val key = GnoKey(ByteArray(32).also { it[31] = 1 })

        // The generator point, compressed.
        assertEquals(
            "0279be667ef9dcbbac55a06295ce870b07029bfcdb2dce28d959f2815b16f81798",
            key.publicKey.joinToString("") { "%02x".format(it) },
        )
        // bech32("g", ripemd160(sha256(public key)))
        assertEquals("g1w508d6qejxtdg4y5r3zarvary0c5xw7kfptewu", key.address)
    }

    @Test
    fun `a signature is 64 bytes and the same every time`() {
        val key = GnoKey.generate()
        val first = key.sign("hello".toByteArray())

        assertEquals(64, first.size)
        assertEquals(first.toList(), key.sign("hello".toByteArray()).toList())
    }

    @Test
    fun `the sign document has sorted keys and leaves out empty arguments`() {
        val doc = GnoTx.signDoc(
            caller = "g1abc",
            msg = GnoCall("gno.land/r/x/bivr", "Claim"),
            chainId = "dev",
            accountNumber = 5,
            sequence = 2,
            gasWanted = 1000,
            gasFeeUgnot = 1,
        )

        assertEquals(
            """{"account_number":"5","chain_id":"dev",""" +
                """"fee":{"amount":[{"amount":"1","denom":"ugnot"}],"gas":"1000"},"memo":"",""" +
                """"msgs":[{"@type":"/vm.m_call","caller":"g1abc","func":"Claim","max_deposit":"",""" +
                """"pkg_path":"gno.land/r/x/bivr","send":""}],"sequence":"2"}""",
            doc,
        )
    }

    @Test
    fun `words are cleaned for a check-in`() {
        assertEquals("meerkat", toCheckInWord("  meerkat! "))
        assertEquals("stand up", toCheckInWord("stand  (up)"))
        assertEquals("won't", toCheckInWord("won’t"))
        assertEquals("кіт", toCheckInWord("кіт,"))
        assertEquals("9-to-5", toCheckInWord("9-to-5"))
        assertNull(toCheckInWord("?!"))
    }

    @Test
    fun `a transfer is signed as the chain writes it`() {
        val doc = GnoTx.signDoc("g1abc", GnoTransfer("g1def", 250), "dev", 1, 0, 1000, 1)

        assertEquals(
            """{"account_number":"1","chain_id":"dev",""" +
                """"fee":{"amount":[{"amount":"1","denom":"ugnot"}],"gas":"1000"},"memo":"",""" +
                """"msgs":[{"@type":"/bank.MsgSend","amount":"250ugnot",""" +
                """"from_address":"g1abc","to_address":"g1def"}],"sequence":"0"}""",
            doc,
        )
    }

    @Test
    fun `only a whole address is accepted`() {
        val address = GnoKey.generate().address

        assertTrue(isGnoAddress(address))
        assertFalse(isGnoAddress(address.dropLast(1)))
        assertFalse(isGnoAddress(address.dropLast(1) + if (address.last() == 'q') "p" else "q"))
        assertFalse(isGnoAddress("cosmos" + address.drop(2)))
        assertFalse(isGnoAddress(""))
    }

    @Test
    fun `a dry run result gives its gas and its failure`() {
        // field 3 = gas used 1000, zigzag encoded
        assertEquals(1000, Simulation.parse(byteArrayOf(0x18, 0xd0.toByte(), 0x0f)).gasUsed)
        // ResponseBase{Error: Any{type "/x"}, Log: "no"}
        val failed = Simulation.parse(byteArrayOf(0x0a, 0x0a, 0x0a, 0x04, 0x0a, 0x02, '/'.code.toByte(), 'x'.code.toByte(), 0x22, 0x02, 'n'.code.toByte(), 'o'.code.toByte()))
        assertEquals("/x", failed.errorType)
        assertEquals("no", failed.log)
    }
}
